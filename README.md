# Local AI Item Appraiser

Local AI Item Appraiser is an open-source Android application for identifying items from front and back photos and generating a practical resale appraisal. It uses a vision-capable model through OpenRouter and displays the suggested identity, condition, estimated value, value factors, and listing tips.

## Privacy

The app uses a bring-your-own-key (BYOK) model. Your OpenRouter API key and selected model ID are stored on your device in encrypted Android preferences. There is no app-owned server, account, analytics, or third-party backend.

When you test the connection, the app sends a short text request to OpenRouter. When you request an appraisal, it compresses the two selected photos and sends them, your optional notes, and the request to OpenRouter. OpenRouter and the model provider you select process those requests under their own privacy policies. Photos are not uploaded until you request an appraisal.

## OpenRouter setup

1. Create an account at https://openrouter.ai/ and generate an API key from the Keys page.
2. In the app, enter the key and choose a vision-capable model available to your account. The default is `google/gemini-2.0-flash-exp:free`; availability and pricing can change, so check the current OpenRouter model catalog before use.
3. Use Test Connection to verify the key and model, then save the settings.

You can enter any model ID in the selector. A model must support image input for appraisals; the connection test checks whether it can answer a text request but does not confirm vision support.

## Download the APK

Open the repository's Actions tab, select the latest successful Build Android APK run, and download the `item-appraiser-debug-apk` artifact. Artifacts are available for the retention period configured by GitHub Actions.

When a version tag is pushed, the workflow also attaches `app-debug.apk` to the corresponding GitHub Release.

## Build locally

Install JDK 17 and Android SDK platform/build tools for API 35. Then run:

```sh
./gradlew assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## License

This project is distributed under the MIT License. See `LICENSE`.
