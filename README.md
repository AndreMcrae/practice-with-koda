# Practice with Koda — Java desktop edition

This is the Java desktop edition of the existing HTML/CSS/JavaScript prototype. It uses Swing, Java Sound, and MIDI, with optional FlatLaf styling.

New to the project? Start with [`PROJECT_GUIDE.md`](PROJECT_GUIDE.md). It explains the classes, Java/Swing vocabulary, timer, music generator, MIDI playback, and tuner in plain language.

## Open in IntelliJ IDEA

1. In IntelliJ, choose **File → Open**.
2. Select the `PracticeWithKodaJava` folder.
3. Trust the project if IntelliJ asks.
4. Set **Project SDK** to JDK 17 or newer.
5. Sync the Maven project, then open `src/main/java/com/practicewithkoda/Main.java`.
6. Click the green Run arrow beside `main`.

Do not open `build/classes/com/practicewithkoda/Main.class`. That is compiled output and IntelliJ displays it as a decompiled, read-only file. If the top run selector says `Current File`, select **Practice with Koda** from that selector instead.

The application includes:

- Practice with Koda home screen
- Start, pause, resume, and end practice-session timer
- Harmonic dictation progression generator
- Grand-staff rendering and figured-bass input
- MIDI piano, electric-piano, and string playback
- Chromatic tuner using the computer microphone
- Instrument transposition presets
- Twelve chromatic reference drones

## Build a Windows EXE installer

Install a full JDK 17+ that includes `javac`, `jar`, and `jpackage`. Then run this from PowerShell:

```powershell
cd "C:\Users\slapp\Documents\Codex\2026-04-30\so-i-want-you-to-create\PracticeWithKodaJava"
.\build-exe.ps1
```

The installer is written to `dist`. `jpackage --type exe` may require the WiX Toolset on Windows. If it reports that WiX is missing, install WiX 3.x and run the script again.

## Melody sources

Melodic Dictation uses short, transposed soprano excerpts from Bach chorales BWV 273, 274, 280, 281, and 290, transcribed from the [music21 Bach corpus](https://github.com/cuthbertLab/music21/tree/master/music21/corpus/bach). The solution shows the work and measure numbers. Dotted values may be written as equivalent tied notes.

## Koda Artwork

The listening and timer poses were made with Codex's built-in image generation using the existing violin portrait as a reference. The prompts kept Koda's teal feathers, backward orange cap, and hoodie on a transparent background. One asked for a tilted head and a wing cupped beside the ear, with no props. The other asked for a cream kitchen timer and a thumbs-up pose, with no text.

## Microphone permission

The tuner uses the default Windows recording device. If it cannot start, enable microphone access for desktop apps in Windows Privacy & Security settings.
