"""D3 glasses dataset: build eye-pair crops from labelled face photos (PC only, nothing here ships in the app).

Sources
  --manifest  build/ruleb-set-20261124/manifest.txt  (name|LABEL|note|path; photos in the folder next to it)
  --labels    a folder pulled from the phone's files/glasses_labels (<stem>.jpg + <stem>.label.json)

For every photo the MediaPipe face landmarker (the same face_landmarker.task the app ships) finds the eyes. The
photo is tried at 0/90/180/270 degrees and the upright one is kept, so raw camera JPEGs need no rotation rule.
Each eye becomes a square crop centred a little above the eye centre (the upper lid is where faint reflections
sit), side = SIDE * inter-eye distance, resized to SIZE px. The image-left eye is mirrored so both crops face
the same way. Output: an .npz with x [N,2,SIZE,SIZE,3] uint8, y [N] (1 = eyes not clear), group, name.
"""
import argparse, json, pathlib, sys

import cv2
import mediapipe as mp
import numpy as np

SIZE = 64
SIDE = 0.62      # crop side in inter-eye distances
LIFT = 0.10      # crop centre moved up by this many inter-eye distances
EYE_L = (33, 133, 159, 145)    # image-left eye: corners, upper lid, lower lid
EYE_R = (362, 263, 386, 374)
MOUTH = 13

def landmarker(task):
    o = mp.tasks.vision.FaceLandmarkerOptions(
        base_options=mp.tasks.BaseOptions(model_asset_path=str(task)), num_faces=2)
    return mp.tasks.vision.FaceLandmarker.create_from_options(o)

def upright_landmarks(det, rgb):
    for k in range(4):
        img = np.ascontiguousarray(np.rot90(rgb, k))
        res = det.detect(mp.Image(image_format=mp.ImageFormat.SRGB, data=img))
        if len(res.face_landmarks) != 1:
            continue
        lm = res.face_landmarks[0]; h, w = img.shape[:2]
        pts = np.array([[p.x * w, p.y * h] for p in lm])
        eyes_y = pts[[EYE_L[0], EYE_R[0]], 1].mean()
        if eyes_y < pts[MOUTH, 1] and pts[EYE_L[0], 0] < pts[EYE_R[1], 0]:
            return img, pts
    return None, None

def eye_crop(img, pts, ids, iod, mirror):
    c = pts[list(ids)].mean(axis=0); c[1] -= LIFT * iod
    half = SIDE * iod / 2
    src = np.float32([[c[0] - half, c[1] - half], [c[0] + half, c[1] - half], [c[0] - half, c[1] + half]])
    dst = np.float32([[0, 0], [SIZE, 0], [0, SIZE]])
    crop = cv2.warpAffine(img, cv2.getAffineTransform(src, dst), (SIZE, SIZE), flags=cv2.INTER_AREA,
                          borderMode=cv2.BORDER_REPLICATE)
    return crop[:, ::-1] if mirror else crop

def pair(det, path):
    rgb = cv2.cvtColor(cv2.imread(str(path)), cv2.COLOR_BGR2RGB)
    img, pts = upright_landmarks(det, rgb)
    if img is None:
        return None
    iod = np.linalg.norm(pts[list(EYE_L)].mean(0) - pts[list(EYE_R)].mean(0))
    return np.stack([eye_crop(img, pts, EYE_L, iod, True), eye_crop(img, pts, EYE_R, iod, False)])

def items(args):
    if args.manifest:
        m = pathlib.Path(args.manifest)
        for line in m.read_text(encoding="utf-8-sig").splitlines():
            if not line.strip():
                continue
            name, label = line.split("|")[:2]
            yield m.parent / "photos" / name, int(label.startswith("FAIL")), args.manifest_group, name
    if args.labels:
        skip = set(args.skip or [])
        for j in sorted(pathlib.Path(args.labels).glob("*.label.json")):
            d = json.loads(j.read_text(encoding="utf-8"))
            if d["stem"] in skip:
                continue
            group = d.get("person") or d["stem"][:11]    # no person id yet: date + hour as a stand-in
            yield j.parent / f"{d['stem']}.jpg", int(d["label"] == "eyes_unclear"), group, d["stem"]

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--task", required=True)
    ap.add_argument("--manifest"); ap.add_argument("--manifest-group", default="p01")
    ap.add_argument("--labels"); ap.add_argument("--skip", nargs="*")
    ap.add_argument("--out", required=True); ap.add_argument("--sheet")
    a = ap.parse_args()
    det = landmarker(a.task)
    xs, ys, gs, ns, missed = [], [], [], [], []
    for path, y, g, n in items(a):
        p = pair(det, path)
        if p is None:
            missed.append(n); continue
        xs.append(p); ys.append(y); gs.append(g); ns.append(n)
    np.savez_compressed(a.out, x=np.array(xs), y=np.array(ys), group=np.array(gs), name=np.array(ns))
    print(f"pairs={len(xs)} unclear={sum(ys)} clear={len(ys) - sum(ys)} groups={sorted(set(gs))} missed={missed}")
    if a.sheet and xs:
        tiles = [cv2.copyMakeBorder(np.hstack(p), 2, 2, 2, 2, cv2.BORDER_CONSTANT,
                 value=(220, 40, 40) if y else (40, 180, 40)) for p, y in zip(xs, ys)]
        rows = [np.hstack(tiles[i:i + 8] + [np.zeros_like(tiles[0])] * (8 - len(tiles[i:i + 8])))
                for i in range(0, len(tiles), 8)]
        cv2.imwrite(a.sheet, cv2.cvtColor(np.vstack(rows), cv2.COLOR_RGB2BGR))

if __name__ == "__main__":
    sys.exit(main())
