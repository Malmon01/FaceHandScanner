"""Convert the bundled face ONNX models to FP16 weights and compare them with the FP32 originals on this PC.

Usage: python -I tools/Convert-FaceModelsFp16.py <output-folder>
Inputs and outputs stay float32 (keep_io_types) so the app's tensor checks and pre/post-processing are unchanged.
The PC comparison only shows numeric drift on synthetic inputs; the device JPEG regression decides whether a model ships.
"""
import hashlib
import json
import pathlib
import sys

import numpy as np
import onnx
import onnxruntime as ort
from onnxruntime.transformers import float16

ROOT = pathlib.Path(__file__).resolve().parent.parent
ASSETS = ROOT / "app/src/main/assets/face_accessories"
MODELS = ["hhc_is_l_48x48.onnx", "mwc_l_48x48.onnx", "yolomit_t_wholebody28_1x3x480x640.onnx",
          "face_attrib_net.onnx", "face_hat_parsing.onnx"]


def sha256(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def sort_nodes(graph):
    # The converter appends input casts for blocked ops after their consumers; restore topological order.
    ready = {i.name for i in graph.input} | {i.name for i in graph.initializer} | {""}
    pending, ordered = list(graph.node), []
    while pending:
        rest = [n for n in pending if not all(i in ready for i in n.input)]
        if len(rest) == len(pending):
            raise ValueError("graph has a cycle or an unknown input")
        for node in pending:
            if node not in rest:
                ordered.append(node)
                ready.update(node.output)
        pending = rest
    del graph.node[:]
    graph.node.extend(ordered)


def feeds(session, rng):
    result = {}
    for item in session.get_inputs():
        shape = [d if isinstance(d, int) else 1 for d in item.shape]
        result[item.name] = rng.random(shape, dtype=np.float32)
    return result


def compare(fp32, fp16, rounds=5):
    options = ort.SessionOptions()
    options.intra_op_num_threads = 4
    a = ort.InferenceSession(str(fp32), options, providers=["CPUExecutionProvider"])
    b = ort.InferenceSession(str(fp16), options, providers=["CPUExecutionProvider"])
    rng = np.random.default_rng(7)
    worst = {}
    for _ in range(rounds):
        x = feeds(a, rng)
        for meta, ra, rb in zip(a.get_outputs(), a.run(None, x), b.run(None, x)):
            if np.issubdtype(ra.dtype, np.floating):
                diff = float(np.max(np.abs(ra.astype(np.float64) - rb.astype(np.float64))))
                scale = float(np.max(np.abs(ra))) or 1.0
                entry = {"maxAbsDiff": diff, "maxAbs": scale}
                old = worst.get(meta.name)
                if not old or diff > old["maxAbsDiff"]:
                    worst[meta.name] = entry
            else:
                agree = float(np.mean(ra == rb))
                old = worst.get(meta.name)
                if not old or agree < old["agreement"]:
                    worst[meta.name] = {"agreement": agree}
    return worst


def main():
    out = pathlib.Path(sys.argv[1]).resolve()
    out.mkdir(parents=True, exist_ok=True)
    report = []
    for name in MODELS:
        source = ASSETS / name
        target = out / name
        model = onnx.load(str(source))
        # Cast nodes are named after the node they feed; unnamed nodes would produce duplicate outputs.
        for index, node in enumerate(model.graph.node):
            if not node.name:
                node.name = f"{node.op_type}_{index}"
        # IsInf/IsNaN have no float16 kernels; the parser's "invalid" output uses them.
        converted = float16.convert_float_to_float16(
            model, keep_io_types=True, op_block_list=float16.DEFAULT_OP_BLOCK_LIST + ["IsInf", "IsNaN"])
        sort_nodes(converted.graph)
        onnx.save(converted, str(target))
        onnx.checker.check_model(str(target))
        row = {"model": name, "fp32Bytes": source.stat().st_size, "fp16Bytes": target.stat().st_size,
               "fp16Sha256": sha256(target), "outputs": compare(source, target)}
        report.append(row)
        print(f"{name}: {row['fp32Bytes'] / 2**20:.1f} -> {row['fp16Bytes'] / 2**20:.1f} MB  {row['outputs']}")
    (out / "fp16-report.json").write_text(json.dumps(report, indent=2) + "\n")


if __name__ == "__main__":
    main()
