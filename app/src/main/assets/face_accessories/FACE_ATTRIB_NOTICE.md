# FaceAttribNet provenance and preprocessing

ONNX export by Yakhyokhuja Valikhujaev from Qualcomm FaceAttribNet.
Source: https://github.com/yakhyo/face-attribute
Release: https://github.com/yakhyo/face-attribute/releases/download/weights/face_attrib_net.onnx
Official architecture: https://github.com/qualcomm/ai-hub-models/tree/main/src/qai_hub_models/models/face_attrib_net
License: BSD-3-Clause, copyright 2025 Qualcomm Technologies, Inc. and/or subsidiaries; 2026 Yakhyokhuja Valikhujaev. See FACE_ATTRIB_LICENSE.txt.

Original face_attrib_net.onnx: 43,296,036 bytes, SHA-256 1bf7c6453bec2fb28e0830f3a76dceb9ffd020124f87b28da5355940a7bc6e48
Bundled face_attrib_net.onnx: 21,683,323 bytes, SHA-256 a45e2a1c8f9a058cc2e15edd1cad54e4f4c3b767e99e13b978ab8c9ecbf2509d
Modified 2026-11-09: weights and internal compute converted to float16 (onnxruntime.transformers.float16, keep_io_types=True); input and output remain float32. See tools/Convert-FaceModelsFp16.py.

Input image: float32 RGB/255 NCHW [1,3,128,128]. Crop the actual detected FACE, not the head/hair search box. Resize preserving aspect ratio with area shrink/bilinear enlarge, uint8 rounding, then centered black padding. No second mean/std normalization; it is baked into the graph.
Output probability: float32 [1,5], independent heads in order left_eye_open, right_eye_open, eyeglasses, mask, sunglasses. The app uses sunglasses (index4), mask (index3, since 2026-11-18, replacing MWC), both eye-open heads (index0/1) and eyeglasses (index2) for clear-glasses confirmation; eyeglasses must never be interpreted as sunglasses. Existing accurate ML Kit eye/landmark checks still run separately. The unused sgc_is_s model file was removed on 2026-11-18.

HHC, MWC and the YOLOMIT head detector were removed on 2026-11-18; the app now bundles only this ONNX model plus the MediaPipe segmenter. This model change does not add identity comparison or liveness. Thresholds .50 clear / .65 present remain experimental and must be validated on target devices and user groups. This is not an accuracy certification.
