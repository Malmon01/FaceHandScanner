"""D3 glasses: teacher (DINOv2-S, PC only) + tiny student (ships if it ever passes), evaluated by held-out group.

Input: the .npz from prepare.py. Every evaluation holds out one whole group (a person, or a shooting session
while we have only one person) and trains on the rest, so the score never comes from a near-duplicate shot.

  teacher  DINOv2 ViT-S/14 (Apache-2.0, facebookresearch/dinov2) frozen; CLS features of both eye crops at
           112 px, concatenated, + logistic regression. Used only on the PC.
  student  small CNN on the two crops stacked as 6 channels (64x64). Trained on the labels plus the
           teacher's held-out probabilities (soft targets), with brightness/contrast/shift/blur augmentation.
           --export writes the student trained on all data to ONNX.
"""
import argparse, json, time

import numpy as np
import torch, torch.nn as nn, torch.nn.functional as F
from sklearn.linear_model import LogisticRegression

torch.set_num_threads(8)

class Student(nn.Module):
    def __init__(self, w=16):
        super().__init__()
        def block(i, o):
            return nn.Sequential(nn.Conv2d(i, o, 3, padding=1, bias=False), nn.BatchNorm2d(o), nn.ReLU(inplace=True),
                                 nn.Conv2d(o, o, 3, padding=1, groups=o, bias=False), nn.Conv2d(o, o, 1, bias=False),
                                 nn.BatchNorm2d(o), nn.ReLU(inplace=True), nn.MaxPool2d(2))
        self.f = nn.Sequential(block(6, w), block(w, w * 2), block(w * 2, w * 4), block(w * 4, w * 4))
        self.head = nn.Linear(w * 4, 1)

    def forward(self, x):                      # x: [B,6,64,64] float 0..1
        return self.head(self.f(x).mean((2, 3))).squeeze(1)

def to_tensor(x):                              # [N,2,H,W,3] uint8 -> [N,6,H,W]
    t = torch.from_numpy(x).float() / 255
    return t.permute(0, 1, 4, 2, 3).reshape(len(x), 6, x.shape[2], x.shape[3])

def augment(t):
    b = t.shape[0]
    t = t * (0.7 + 0.6 * torch.rand(b, 1, 1, 1)) + (torch.rand(b, 1, 1, 1) - 0.5) * 0.2      # exposure
    m = t.mean((2, 3), keepdim=True); t = (t - m) * (0.8 + 0.4 * torch.rand(b, 1, 1, 1)) + m   # contrast
    dx, dy = np.random.randint(-4, 5, 2); t = torch.roll(t, (int(dy), int(dx)), (2, 3))        # shift
    if np.random.rand() < .3:                                                                  # mild blur
        t = F.avg_pool2d(F.pad(t, (1, 1, 1, 1), mode="replicate"), 3, 1)
    swap = torch.rand(b) < .5                                                                  # eye order
    t[swap] = torch.cat([t[swap, 3:], t[swap, :3]], 1)
    return t.clamp(0, 1)

def train_student(x, y, soft, epochs, seed, alpha=.5):
    torch.manual_seed(seed); np.random.seed(seed)
    m = Student(); opt = torch.optim.AdamW(m.parameters(), 3e-3, weight_decay=1e-3)
    t = to_tensor(x); target = torch.tensor(alpha * y + (1 - alpha) * soft, dtype=torch.float32)
    pos = max(y.mean(), 1e-3); w = torch.tensor(np.where(y == 1, .5 / pos, .5 / max(1 - pos, 1e-3)), dtype=torch.float32)
    sched = torch.optim.lr_scheduler.OneCycleLR(opt, 3e-3, total_steps=epochs)
    m.train()
    for _ in range(epochs):
        idx = torch.randperm(len(t))
        for s in range(0, len(t), 32):
            i = idx[s:s + 32]
            loss = (F.binary_cross_entropy_with_logits(m(augment(t[i].clone())), target[i], reduction="none") * w[i]).mean()
            opt.zero_grad(); loss.backward(); opt.step()
        sched.step()
    return m.eval()

def teacher_features(x):
    dino = torch.hub.load("facebookresearch/dinov2", "dinov2_vits14", verbose=False).eval()
    mean = torch.tensor([.485, .456, .406]).view(1, 3, 1, 1); std = torch.tensor([.229, .224, .225]).view(1, 3, 1, 1)
    out = []
    with torch.no_grad():
        for eye in (0, 1):
            t = torch.from_numpy(x[:, eye]).float().permute(0, 3, 1, 2) / 255
            t = (F.interpolate(t, 112, mode="bilinear", antialias=True) - mean) / std
            out.append(torch.cat([dino(t[i:i + 16]) for i in range(0, len(t), 16)]).numpy())
    return np.concatenate(out, 1)

def report(name, p, y, names, thr=.5):
    pred = (p >= thr).astype(int)
    tp = int(((pred == 1) & (y == 1)).sum()); tn = int(((pred == 0) & (y == 0)).sum())
    wrong = [str(n) for n, a, b in zip(names, pred, y) if a != b]
    print(f"{name:8s} correct {tp + tn}/{len(y)}  unclear caught {tp}/{int(y.sum())}  "
          f"clear wrongly rejected {int(((pred == 1) & (y == 0)).sum())}/{int((y == 0).sum())}  wrong={wrong}")
    return {"correct": tp + tn, "n": len(y), "caught": tp, "unclear": int(y.sum()),
            "false_reject": int(((pred == 1) & (y == 0)).sum()), "clear": int((y == 0).sum()), "wrong": wrong}

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--data", required=True); ap.add_argument("--group-by", default="group",
                    help="'group' or 'series' (letter after the last underscore, e.g. zzB_A1 -> A)")
    ap.add_argument("--epochs", type=int, default=120); ap.add_argument("--seeds", type=int, default=3)
    ap.add_argument("--export"); ap.add_argument("--json")
    a = ap.parse_args()
    d = np.load(a.data); x, y, names = d["x"], d["y"].astype(float), d["name"]
    groups = np.array([str(n).split("_")[-1][0] for n in names]) if a.group_by == "series" else d["group"]
    print(f"n={len(y)} unclear={int(y.sum())} groups={dict(zip(*np.unique(groups, return_counts=True)))}")

    feats = teacher_features(x)
    p_teacher = np.zeros(len(y)); p_student = np.zeros(len(y))
    for g in np.unique(groups):
        te = groups == g; tr = ~te
        if len(np.unique(y[tr])) < 2:
            p_teacher[te] = y[tr].mean(); p_student[te] = y[tr].mean(); continue
        lr = LogisticRegression(C=.5, max_iter=5000, class_weight="balanced").fit(feats[tr], y[tr])
        p_teacher[te] = lr.predict_proba(feats[te])[:, 1]
        # soft targets for the student's training rows come from a teacher that did not see those rows either
        soft = np.zeros(tr.sum()); tr_idx = np.where(tr)[0]
        for g2 in np.unique(groups[tr]):
            inner = groups[tr] == g2
            if len(np.unique(y[tr][~inner])) < 2: soft[inner] = y[tr][inner]; continue
            soft[inner] = LogisticRegression(C=.5, max_iter=5000, class_weight="balanced").fit(
                feats[tr_idx[~inner]], y[tr][~inner]).predict_proba(feats[tr_idx[inner]])[:, 1]
        probs = []
        for s in range(a.seeds):
            m = train_student(x[tr], y[tr], soft, a.epochs, s)
            with torch.no_grad(): probs.append(torch.sigmoid(m(to_tensor(x[te]))).numpy())
        p_student[te] = np.mean(probs, 0)
    res = {"teacher": report("teacher", p_teacher, y, names), "student": report("student", p_student, y, names)}

    if a.export:
        soft_all = LogisticRegression(C=.5, max_iter=5000, class_weight="balanced").fit(feats, y).predict_proba(feats)[:, 1]
        m = train_student(x, y, soft_all, a.epochs, 0)
        params = sum(p.numel() for p in m.parameters())
        torch.onnx.export(m, torch.zeros(1, 6, 64, 64), a.export, input_names=["eyes"], output_names=["logit"],
                          opset_version=17, dynamo=False)
        res["export"] = {"params": params, "path": a.export}
        print(f"exported {a.export} params={params}")
    if a.json:
        open(a.json, "w", encoding="utf-8").write(json.dumps(res, indent=1))

if __name__ == "__main__":
    t0 = time.time(); main(); print(f"time {time.time() - t0:.0f}s")
