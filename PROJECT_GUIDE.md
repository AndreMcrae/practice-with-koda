# Practice with Koda: beginner project guide

This document is the map of the Java project. You do **not** need to understand every line before editing it.

## The only source file you should edit right now

Open:

`src/main/java/com/practicewithkoda/Main.java`

Ignore `build/classes`. Files ending in `.class` are compiled machine-readable output. IntelliJ decompiles them for viewing, but they are not your source code.

## What happens when the program starts

1. Java enters `Main.main()`.
2. `SwingUtilities.invokeLater(...)` starts the user interface safely.
3. Java creates a `KodaFrame`.
4. `KodaFrame` creates three pages: Home, Ear Training, and Tuner.
5. `CardLayout` shows one page at a time when a navigation button is pressed.

## Project map

| Area | Class in `Main.java` | What to edit there |
|---|---|---|
| Main window | `KodaFrame` | Window size, title, header, navigation |
| Home screen | `HomePanel` | Start Practice button, dashboard cards, home wording |
| Session timing | `PracticeTimer` | Start, pause, resume, and end behavior |
| Harmonic dictation UI | `EarTrainingPanel` | Settings, buttons, answer boxes |
| Chord data | `Chord` | Information stored for each generated chord |
| Music theory | `ProgressionGenerator` | Allowed chords, cadence, complexity rules |
| Staff drawing | `StaffPanel` | Clefs, lines, noteheads, stems, figured bass |
| Chord audio | `MidiPlayer` | Piano/string MIDI playback and timing |
| Tuner screen | `TunerPanel` | Instrument menu, note display, drone controls |
| Instrument presets | `InstrumentPreset` | Add transposing instruments |
| Microphone analysis | `PitchDetector` | Audio capture and pitch-detection algorithm |
| Tuner graphics | `TunerGauge` | Needle, arc, tick marks, colors |

## Swing vocabulary used by this app

- `JFrame`: the main desktop window.
- `JPanel`: a container that holds controls or drawings.
- `JButton`: a clickable button.
- `JLabel`: text or an image shown in the UI.
- `JComboBox`: a drop-down menu.
- `JTextField`: a one-line text input.
- `LayoutManager`: decides where components are positioned.
- `ActionListener`: code that runs when a button is clicked.
- Event Dispatch Thread (EDT): Swing's dedicated UI thread.

## How a button works

This pattern appears throughout the project:

```java
JButton start = accentButton("Start Practice", CORAL);
start.addActionListener(event -> timer.start());
```

The first line creates the button. The second says what should happen when it is clicked. `event -> timer.start()` is a Java lambda: a small function passed to the button.

## How the pages work

The window creates a `CardLayout`:

```java
private final CardLayout cards = new CardLayout();
private final JPanel content = new JPanel(cards);
```

Each page is added with a name:

```java
content.add(new HomePanel(...), "home");
content.add(new EarTrainingPanel(), "ear");
content.add(new TunerPanel(), "tuner");
```

Calling `showCard("tuner")` swaps the visible page.

## How the practice timer works

`PracticeTimer` stores:

- `startedAt`: when the current running stretch started.
- `accumulated`: time saved before a pause.
- `running`: whether a session exists.
- `paused`: whether that session is paused.

A Swing timer calls `publish()` four times per second. `publish()` formats elapsed time and tells interested labels to update.

## How harmonic dictation works

`ProgressionGenerator.generate(...)` returns a `List<Chord>`. Each `Chord` contains:

- Roman numeral analysis
- Figured-bass symbol
- MIDI bass pitch
- MIDI upper-voice pitches

The same chord data is used twice:

- `StaffPanel` draws it visually.
- `MidiPlayer` plays it through the computer's MIDI synthesizer.

That is useful design: the generator does not need separate notation data and audio data.

## How the tuner works

1. `PitchDetector` opens the default Windows microphone.
2. It receives 16-bit audio samples at 44,100 samples per second.
3. Very quiet buffers are rejected as room noise.
4. Autocorrelation finds the waveform's repeating period.
5. The period is converted into frequency in hertz.
6. Frequency is converted into a MIDI note and cents sharp/flat.
7. `TunerPanel` updates the note text.
8. `TunerGauge` redraws the needle.

Microphone work happens on a background thread. Swing updates are sent back to the EDT with `SwingUtilities.invokeLater(...)` so the interface remains safe and responsive.

## Safe first edits

Try these before changing algorithms:

1. Change text inside quotes, such as `"Start Practice"`.
2. Change colors near the top of `Main.java`.
3. Add another instrument to `InstrumentPreset`.
4. Change window size in `KodaFrame`.
5. Change playback delay inside `MidiPlayer`.

After each small edit, run the program. Small changes are easier to debug than changing several systems at once.

## Running in IntelliJ

1. Open `src/main/java/com/practicewithkoda/Main.java`.
2. Click the green triangle beside `public static void main`.
3. Choose **Run 'Main.main()'**.

If IntelliJ shows `Main.class` and says **Decompiled class file**, close it and reopen `Main.java` from `src`.

## When this project grows

The next cleanup should move each nested class into its own file. For example:

```text
com.practicewithkoda
  Main.java
  ui/KodaFrame.java
  ui/HomePanel.java
  practice/PracticeTimer.java
  eartraining/ProgressionGenerator.java
  eartraining/StaffPanel.java
  audio/MidiPlayer.java
  tuner/TunerPanel.java
  tuner/PitchDetector.java
```

The current single-file structure is convenient for learning and initial prototyping. Separate files become more useful once multiple people are editing different features.
