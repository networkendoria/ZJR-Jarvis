# ZJR — Zyven Personal AI

ZJR is an Android personal-assistant project. The first milestone is a native Kotlin/Jetpack Compose chat app connected to Gemini through a server-side Cloudflare Worker.

## Project status

- [x] Android app scaffold and dark purple ZJR chat UI
- [x] Gemini bridge Worker (API key stays on the server)
- [ ] Deploy Worker and add its URL to the Android app
- [ ] Build and test the APK
- [ ] Add speech input/output
- [ ] Add an opt-in "Hey Jarvis" wake-word service
- [ ] Add user-controlled memory and Android integrations

## 1. Deploy the Gemini bridge

You need a Cloudflare account and Node.js/npm on a computer or a supported development environment.

From the repository's `backend` folder:

```bash
npm install -g wrangler
wrangler login
wrangler secret put GEMINI_API_KEY
wrangler deploy
```

When prompted, enter a **new** Gemini API key. Do not put the key in this repository, the Android app, or a chat message. The key previously shared in chat should be revoked.

The deploy command prints a Worker URL similar to:

`https://zjr-gemini-bridge.<your-subdomain>.workers.dev`

The Worker uses the Gemini `generateContent` REST endpoint and defaults to `gemini-2.5-flash`. You can change `GEMINI_MODEL` in `backend/wrangler.toml`.

## 2. Connect the Android app

Open `app/build.gradle.kts` and replace:

`https://YOUR-WORKER.workers.dev`

with your deployed Worker URL in `AI_BASE_URL`. This URL is not a secret; the Gemini API key remains in the Worker secret store.

Open the project in Android Studio, allow Gradle sync, then build the APK. The app requires Android 8.0 (API 26) or newer.

## 3. Test the Worker

Open the deployed `/health` endpoint in a browser. It should return:

```json
{"ok":true,"service":"ZJR Gemini bridge"}
```

## Security and platform limits

- Never commit API keys or put them in APK resources, source code, or BuildConfig.
- The Worker currently has basic request validation but is an early prototype. Before public release, add authentication, rate limiting, and stricter origin controls.
- Android does not guarantee Google Assistant-style always-on wake-word behavior for an ordinary app. Wake-word support will be implemented as a separate, user-enabled foreground service with a visible notification.
- Screen, notification, and accessibility features will require clear user permission and will only use content Android makes available.

## Stack

- Kotlin, Jetpack Compose, Android
- Cloudflare Workers
- Google Gemini API
