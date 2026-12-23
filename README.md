# Papyrion

**Papyrion** is an Android app built with Kotlin and Jetpack Compose that converts handwritten notes, images, and PDFs into clean, structured **Markdown** with **LaTeX math** formatting.

## Features
- **Handwritten Notes & PDFs to Markdown:** Extracts headings, lists, tables, code blocks, and step-by-step proofs from note images and multi-page PDFs.
- **LaTeX Math Formatting:** Preserves inline (`$...$`) and display (`$$...$$`) equations for math, physics, and engineering notes.
- **Structured Output & Visual Specs:** Organizes complex diagrams, coordinate mappings, and algorithm traces into clean text specs so study context isn't lost.
- **Noise Filtering:** Designed to ignore ruled notebook lines, page bleed-through, and stray margins.

## Download & Install (Release APK)
1. Go to the **[Releases](https://github.com/SaymubSakeeb/Papyrion/releases)** page of this repository.
2. Download the latest **`app-release.apk`** under **Assets**.
3. Open the downloaded file on your Android device to install.
   > *Note: Because this app is distributed directly outside the Play Store, Google Play Protect may show an "Unknown developer" warning. Tap **More details → Install anyway** to proceed.*

## Tech Stack
- **Language:** Kotlin
- **UI:** Jetpack Compose
- **Build System:** Gradle (Kotlin DSL)
- **Backend / Services:** Firebase

## Building from Source
1. Clone this repository:
   ```bash
   git clone [https://github.com/SaymubSakeeb/Papyrion.git](https://github.com/SaymubSakeeb/Papyrion.git)