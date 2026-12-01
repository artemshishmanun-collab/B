# Pollinations Widget for Android

A standalone Android home-screen chat widget using the Pollinations text API.

## What it does
- Shows the latest assistant reply on the Android home screen.
- Opens a chat screen for a continuing conversation.
- Supports Russian speech input and reads assistant replies aloud using Android TextToSpeech.
- Keeps recent chat history on the device.
- Stores the API key in app-private preferences only. No key is committed to Git.

## API setup
Open the app, tap **Ключ**, and paste your Pollinations API key if your account requires one.
The app calls `https://gen.pollinations.ai/v1/chat/completions` using the OpenAI-compatible messages format.
Default model: `openai/gpt-5.4-nano`.

## Build
A GitHub Actions workflow builds a debug APK when this folder changes.
In GitHub, open **Actions → Build Android Widget APK → latest run → Artifacts** and download `pollinations-widget-debug-apk`.

The APK is for direct installation on Android. You may need to allow installation from the browser or file manager you use to open it.
