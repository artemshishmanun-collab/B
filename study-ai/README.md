# Знаток AI

Offline-first Android tutor for grades 8–9.

- Local Gemma 3 1B INT4 model via Google LiteRT-LM.
- Russian/English OCR with Tesseract.
- Camera and gallery input.
- Subject modes: mathematics, physics, history.
- Model and OCR language packs are downloaded once; inference and OCR then work offline.

## Build
Run `gradle assembleDebug` from this directory with JDK 17 and Android SDK 35 installed.

The Gemma model is gated by its license. The user must accept the model terms on Hugging Face before downloading it in-app.
