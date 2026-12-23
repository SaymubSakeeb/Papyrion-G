# Papyrion

**Papyrion** is an Android app built with Kotlin and Jetpack Compose that converts handwritten notes, images, and PDFs into clean, structured **Markdown** (`.md`) with **LaTeX math** formatting.

## App Features
- **Notes, Images & PDFs to Markdown:** Converts notebook photos, scanned pages, and multi-page PDFs into structured Markdown with YAML metadata, headings, lists, tables, and code blocks.
- **LaTeX Math & Proof Preservation:** Retains inline (`$...$`) and display (`$$...$$`) equations, complex-variable expansions, and step-by-step derivations.
- **Diagram & Trace Visual Specs:** Transcribes visual context—such as array memory layouts, pointer windows, trace tables, and coordinate mappings—into readable specs instead of dropping them.
- **Page Noise Filtering:** Reduces interference from ruled lines, reverse-side bleed-through, and stray margins during extraction.
- **Android Adaptive Launcher Icon:** Configured with a centered cat motif inside the adaptive safe zone so launcher masks do not clip edges.

## Why Convert Notes, Images & PDFs to Markdown?

Raw photos of notebooks and scanned PDFs are easy to capture, but hard to study from, search, or reuse in AI workflows. Turning them into `.md` files keeps your study material durable and portable.

### Why It Is Useful
- **Searchable & Portable:** Plain text opens in any editor, note app, or Git repository without relying on proprietary viewers.
- **Structure & Math Stay Intact:** Preserves formulas, tables, and code snippets instead of trapping them inside raster pixels.
- **Context Beyond Raw OCR:** Supports frontmatter tags, step traces, and compact visual specs for diagrams and proofs.
- **Revision-Friendly:** Easy to proofread, patch OCR/handwriting slips, and track edits across semesters.

### How It Saves Tokens
- **Avoids Image/PDF Tiling Overhead:** Multi-page PDFs and high-res scans can inflate vision prompts with margins, ruled lines, bleed-through, and footers. Markdown strips that overhead down to signal.
- **Higher Signal per Context Window:** Compact text and LaTeX let you fit more lectures, proofs, or examples into a single prompt.
- **Cheaper Follow-Ups & Indexing:** Once converted, Q&A, flashcards, or retrieval chunks reuse text tokens instead of re-sending heavy images or PDFs every turn.
- **Better Code & Formula Grounding:** Models parse and verify code and equations more reliably from clean Markdown than from noisy scans.

## Download & Install (Release APK)
1. Go to **[Releases](https://github.com/SaymubSakeeb/Papyrion/releases)**.
2. Download **`app-release.apk`** under **Assets**.
3. Install it on your Android device.
   - If Android or Google Play Protect warns about an unknown developer on a sideloaded APK, tap **More details -> Install anyway**.

## Tech Stack
- **Language:** Kotlin
- **UI:** Jetpack Compose
- **Build System:** Gradle (Kotlin DSL)
- **Backend / Services:** Firebase

## Building from Source
1. Clone the repository:
   ```bash
   git clone [https://github.com/SaymubSakeeb/Papyrion.git](https://github.com/SaymubSakeeb/Papyrion.git)
