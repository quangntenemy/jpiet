# JPiet

A Java port of [npiet](https://www.bertnase.de/npiet/) with full modern image format support (PNG, GIF, JPEG, BMP).

## Overview

JPiet is a complete implementation of the [Piet programming language](https://www.dangermouse.net/esoteric/piet.html), an esoteric language where programs are works of art. In Piet, color blocks represent numbers and color transitions between adjacent blocks determine commands.

This is a direct port of the original [npiet](https://www.bertnase.de/npiet/) interpreter (v1.3h), rewritten in Java with full support for modern image formats. While npiet requires PPM/PBM/PGM formats (or compiled-in PNG/GIF support), JPiet works with any image format supported by Java's built-in ImageIO — no compilation flags or external libraries needed.

## Features

- **npiet port** — Direct port of npiet v1.3h execution model, producing identical results
- **Full Piet command set** — All 20 commands: push, pop, add, subtract, multiply, divide, mod, not, greater, pointer, switch, duplicate, roll, in(number), in(char), out(number), out(char), and more
- **Modern image formats** — PNG, GIF, JPEG, BMP via Java ImageIO (no external dependencies, no compilation flags)
- **Block selection** — Proper BFS flood-fill for block detection with DP/CC exit selection
- **White slide handling** — Correctly handles white codel transitions per Piet spec
- **8-attempt halt** — Proper implementation of the Piet halting mechanism
- **Trace mode** — Detailed execution tracing for debugging

## Requirements

- Java 8 or higher (`java` and `javac`)
- No external dependencies

## Usage

### Compile

```bash
javac JPiet.java
```

### Run

```bash
# Basic execution
java JPiet program.png

# With trace output
java JPiet program.png --trace

# Verbose mode (shows position, DP, CC)
java JPiet program.png --verbose

# Limit execution steps
java JPiet program.png --steps 10000

# Set codel size (for multi-pixel codels)
java JPiet program.png --codelsize 10

# Use npiet v1.1 behavior
java JPiet program.png --v11

# Model perl piet interpreter bugs
java JPiet program.png --dpbug
```

### Options

| Option | Short | Description |
|--------|-------|-------------|
| `--trace` | `-t` | Enable execution trace |
| `--verbose` | `-v` | Show position, DP, CC |
| `--quiet` | `-q` | Suppress warnings |
| `--warnings` | `-w` | Show warnings (default: on) |
| `--debug` | `-d` | Enable debug output |
| `--steps <n>` | `-e <n>` | Max execution steps (default: unlimited) |
| `--codelsize <n>` | `-cs <n>` | Codel size in pixels (default: auto-guess) |
| `--unknown-black` | `-ub` | Unknown colors treated as black (default: white) |
| `--unknown-error` | `-uu` | Unknown colors cause error |
| `--v11` | | Use npiet v1.1 white slide behavior |
| `--dpbug` | | Model perl piet interpreter bugs |
| `--help` | `-h` | Show help

### Output

JPiet prints program output to stdout and diagnostic messages to stderr:

```bash
$ java JPiet hello.piet
Hello, World!
```

## Testing

JPiet has been verified against multiple Piet programs including:
- Official Piet samples from [David Morgan-Mar's Piet page](https://www.dangermouse.net/esoteric/piet/samples.html)
- Project Euler solutions (problems 001–010) as test cases

See `tests/TEST_RESULTS.md` for detailed test results.

## How It Works

### Color System

Piet uses 18 colors organized as 6 hues × 3 lightness levels:

| Hue | Light 0 | Light 1 | Light 2 |
|-----|---------|---------|---------|
| Red | lR | nR | dR |
| Yellow | lY | nY | dY |
| Green | lG | nG | dY |
| Cyan | lC | nC | dC |
| Blue | lB | nB | dB |
| Magenta | lM | nM | dM |

Plus white (WW) and black (BB).

### Command Decoding

The command is determined by hue and lightness deltas between adjacent codels:

```
dh = (toHue - fromHue + 6) % 6
dl = (toLightness - fromLightness + 3) % 3
command = DECODE[dh][dl]
```

### Execution

1. **Load image** — Convert pixels to color indices
2. **Find start** — First non-white, non-black codel
3. **Main loop**:
   - Flood-fill current block
   - Select exit using DP (direction pointer) and CC (color chooser)
   - Handle white slides
   - Execute command based on color transition
   - Move to next codel
4. **Halt** — After 8 blocked exit attempts

## Building from Source

```bash
# Compile
javac JPiet.java

# Run
java JPiet <image.png>
```

## Compatibility

- ✅ npiet execution model (direct port)
- ✅ All standard Piet interpreters
- ✅ PNG, GIF, JPEG, BMP input (npiet requires PPM/PBM/PGM or compiled-in format support)
- ✅ Linux, macOS, Windows (any Java 8+ environment)

## Comparison with npiet

| Feature | npiet | JPiet |
|---------|-------|-------|
| Language | C | Java |
| Image formats | PPM/PBM/PGM (+ optional PNG/GIF via compile flags) | PNG, GIF, JPEG, BMP (built-in) |
| Compilation | Requires `gcc`, optional GD library | `javac` only, no flags needed |
| Execution model | npiet v1.3h | Identical (direct port) |
| Output | Identical to npiet | Identical to npiet |
| Dependencies | None | Java 8+ runtime |

JPiet eliminates the need for PPM conversion or special compilation flags — just pass any image file directly.

## License

JPiet is released under the **GNU General Public License v3** (GPLv3).

This means:
- You are free to use, modify, and distribute JPiet
- Modified versions must also be released under GPLv3
- Source code must be made available when distributing
- No warranty is provided

See the [GNU GPLv3 license](https://www.gnu.org/licenses/gpl-3.0.html) for full terms.

### Attribution

- **JPiet port and modern image support** by [quangntenemy](https://github.com/quangntenemy) with AI assistance.
  - Complete Java rewrite of npiet's execution model
  - Modern image format support (PNG, GIF, JPEG, BMP) via Java ImageIO
  - Elimination of PPM/PBM/PGM conversion requirement
  - Java port that works without compilation flags or external libraries

- **npiet** by Erik Schoenfelder — Original Piet interpreter (GPLv2+)

- **Test Piet programs** in `tests/` — See [Piet Samples](https://www.dangermouse.net/esoteric/piet/samples.html) by David Morgan-Mar (dmm) for attribution to respective authors

## References

- [Piet Programming Language](https://www.dangermouse.net/esoteric/piet.html)
- [Piet Color Chart](https://www.quantum5.ca/piet/colorchart.html)
- [npiet](https://www.bertnase.de/npiet/) — Original Piet interpreter
- [Piet Online Interpreter](https://piet.gulla.net/)
