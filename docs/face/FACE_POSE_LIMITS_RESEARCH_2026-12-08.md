# Face pose limits: what standards and vendors use (2026-12-08)

Current app (`FacePoseRules.kt`, profile `requested_per_axis_25_v1`): yaw, pitch and roll each max 25°.

| Source | Yaw | Pitch | Roll | Kind | Status |
|---|---|---|---|---|---|
| ISO/IEC 39794-5 / ICAO passport photo (via NIST IFPC 2025 slides) | ±5° | ±5° | ±8° | Official document photo | Secondary source; normative text paywalled |
| ISO/IEC 25447 draft, relaxed profile (NIST IFPC 2025) | up to ±15° | up to ±15° | up to ±20° | Less-constrained capture | Draft (WD2), not final |
| BSI note (NIST IFPC 2022) | <20° | <20° | — | Modern face recognition "quite robust" | Presentation, not a rule |
| VisionLabs LUNA ID (mobile SDK) | default 25°, recommended 15° | default 25°, recommended 15° | default 25° | Commercial selfie SDK | Vendor docs |
| AWS Rekognition | ±45° | 30° down / 45° up | no limit | Search/indexing, not document photo | Vendor docs |
| Microsoft Azure Face | no published number | no published number | — | Gives low/medium/high quality only | Vendor docs |
| iProov | configurable, default not shown | configurable | configurable | Liveness SDK | Not confirmed |

Not found: FaceTec, Innovatrics, Neurotechnology, Regula published numbers.

Takeaway: 25° matches a commercial SDK default; 15° is the vendor-recommended and draft-ISO relaxed level; ±5° is only for passport-grade photos.

Sources:
- https://pages.nist.gov/ifpc/2025/presentations/12.pdf
- https://pages.nist.gov/ifpc/2022/presentations/3_2022-11-07_OFIQ_SOTA.pdf
- https://docs.visionlabs.ai/luna-id/v.1.16.1/working-with/best-shots/estimations/head-pose
- https://docs.aws.amazon.com/rekognition/latest/dg/recommendations-facial-input-images-search.html
- https://docs.aws.amazon.com/rekognition/latest/dg/recommendations-camera-image-video.html
- https://learn.microsoft.com/en-us/azure/ai-services/computer-vision/concept-face-detection
- https://docs.iproov.com/docs/Content/ImplementationGuide/biometric-sdk/ios/sdk-ios-capture-options.htm
