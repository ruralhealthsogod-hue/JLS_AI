# JLS AI — Jerome Legaspi Semion

A local AI chat application with a ChatGPT/Gemini-inspired interface, animated aurora background, chat history, streaming responses, light/dark mode, and strict direct-answer behavior.

## Requirements
- Windows 10/11
- Node.js 20 or newer
- Ollama for Windows

## Install and run
1. Install Ollama: https://ollama.com/download
2. Open Command Prompt and download the model:
   ```bash
   ollama pull qwen3:4b
   ```
3. Extract this ZIP.
4. Open Command Prompt in the extracted `JLS_AI` folder and run:
   ```bash
   npm install
   npm run dev
   ```
5. Open the local address shown by Vite, normally http://localhost:5173.

Ollama normally runs its local API at http://localhost:11434. Keep Ollama running while using JLS AI.

## Unlimited credits
JLS AI does not implement an app-side message or credit counter. Local Ollama inference does not charge per message. It is not literally unlimited: your computer's memory, processing power, storage, and model capabilities limit usage.

## Features
- JLS identity: Jerome Legaspi Semion
- Direct-answer system prompt: only answer what was asked; no unnecessary explanation
- Streaming chat responses
- Saved local chat history (browser local storage)
- Create and delete conversations
- Animated background
- Responsive ChatGPT/Gemini-inspired layout
- Light/dark theme
- Model name can be changed in the settings menu

## Troubleshooting
- If the app says Ollama is not connected, start the Ollama Windows application.
- If the model is missing, run `ollama pull qwen3:4b`.
- If the Android APK shows `Failed to fetch` while the Ollama URL opens in Chrome, rebuild the APK with the current Android `MainActivity.java`. The app uses Capacitor HTTPS locally and connects to Ollama over HTTP on the private LAN; Android WebView mixed-content compatibility is enabled in this build. Keep the Ollama server restricted to your trusted private network.
- If you use a different model, enter its exact Ollama model tag in JLS Settings.
- The app calls Ollama directly from the browser at localhost:11434. If your browser blocks the local request, ensure Ollama is updated and its local origin/CORS settings allow the Vite origin.

## Privacy
Chat history is stored in this browser's local storage. Prompts are sent to your local Ollama instance, not to a hosted AI provider by this app. This project does not include cloud accounts, remote sync, or hosted model access.

## File uploads
Use the paperclip button beside the message box to attach multiple files. Supported formats include images, PDF, DOCX, TXT, MD, CSV, JSON, and common text/code files. Files are limited to 15 MB each.

- Text documents, PDF, and DOCX are extracted in the browser and included in the prompt.
- Images are sent to Ollama as image inputs. The selected model must support vision. For example, run `ollama pull qwen2.5vl:3b`, then select `qwen2.5vl:3b` in JLS Settings to ask questions about images.
- Scanned PDFs may not yield readable text because OCR is not included.


## Google web research
JLS can automatically search Google results and use the retrieved snippets to prepare researched answers with clickable source references.

### Configure search
1. Create an account and obtain a Google Search API key from SerpAPI: https://serpapi.com/
2. In the project folder, copy `.env.example` to `.env`.
3. Open `.env` and replace the placeholder with your key:
   ```env
   SERPAPI_KEY=your_real_key_here
   PORT=3001
   ```
4. Run `npm install` once, then `npm run dev`.
5. Keep Ollama running. Open the Vite URL shown in the terminal (normally http://localhost:5173).

The Web ON control enables automatic research for questions and information requests. Greetings and obvious writing/translation tasks skip web search. Turn Web OFF to answer using the local model only.

### Research quality and limitations
- Search results are retrieved from Google's search engine through SerpAPI. This is a third-party search service, not Google's official API.
- The local Ollama model reads the returned titles and snippets and synthesizes an answer with source links. It does not automatically read every full webpage.
- Search-provider account limits and fees may apply. No search provider offers literally unlimited free searches.
- For high-stakes decisions, verify source pages directly. JLS is designed to write with experienced professional quality, but it must not claim real-world professional credentials.
- Keep the `.env` file private. The key is used only by the local server and is not embedded in the browser bundle.


## Attachment troubleshooting and supported files
The composer now has a visible **Attach** button and supports drag-and-drop. Attach multiple files in one message (maximum 15 MB each).

Supported:
- Images: PNG, JPG/JPEG, WEBP, GIF and other browser-readable image types.
- Documents: PDF, DOCX, TXT, MD, CSV, JSON, XML, HTML, and common source/code text files.

Images require a vision-capable Ollama model. Install one with:
```bash
ollama pull qwen2.5vl:3b
```
Then select `qwen2.5vl:3b` in JLS Settings before sending image attachments. Text-only models such as `qwen3:4b` cannot interpret image content.

PDF and DOCX uploads are parsed locally in the browser before their text is sent to Ollama. Scanned/image-only PDFs may need OCR, which is not built into this version.
