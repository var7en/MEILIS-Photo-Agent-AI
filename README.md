<p align="center"><img src="assets/branding/mark.svg" width="124" alt="MEILIS"></p>
<h1 align="center">MEILIS Photo Agent AI</h1>

<p align="center"><a href="README.ru.md">Русский</a> · <a href="https://github.com/var7en/MEILIS-Photo-Agent-AI/releases/tag/v0.12">Android APK</a> · <a href="docs/BUILD.md">Build</a> · <a href="docs/RESTORE.md">Restore</a></p>

An experimental Android photo assistant. Attach a portrait in chat and remove the background locally, or use the studio to create an image from a prompt. No account is required. The first target is the Samsung Galaxy S24 Ultra.

| Chat | Local generation test |
| --- | --- |
| <img src="screenshots/chat.png" width="245" alt="Chat screen in Russian"> | <img src="screenshots/lake.png" width="245" alt="Mountain lake at sunrise, four-step output"> |

The lake is an actual 288 × 512 export from the previous Android build using Realistic Vision, Euler, four steps and seed 2016445910. It demonstrates the pipeline. Four steps produced visible blur. Physical phone performance has not been measured.

## What to install

| Goal | Required download |
| --- | --- |
| Crop, mirror, rotate, monochrome, sepia, portrait cutout | None. MODNet is included. |
| PNG, JPEG, WebP, BMP, PDF, zoom GIF or MP4 | None. Animation uses one input frame. |
| Local text chat and translation | Qwen3 0.6B, about 640 MB |
| Generate or restyle images | One of Stable Diffusion 1.5, Realistic Vision or DreamShaper 8, about 2.13–4.27 GB |

Version 0.12 is a test build for ARM64, Android 9 or newer. The app ID stays `ai.savi4` for upgrades. Back up important exports before changing signing keys. The optional API sends chat text to the endpoint you configure. Leave it disabled for local chat.

The registry lists 143 candidates and components. Only five have runtime integration. A download does not imply device support. See [project status](PROJECT_STATUS.md), [roadmap](UNFINISHED_TASKS.md), [architecture](ARCHITECTURE.md), [third-party notices](THIRD_PARTY_NOTICES.md) and [development branch](https://github.com/var7en/MEILIS-Photo-Agent-AI/tree/meilis-photo-agent-ai).
