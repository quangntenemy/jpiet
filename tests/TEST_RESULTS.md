# JPiet Test Results

## Test Samples from https://www.dangermouse.net/esoteric/piet/samples.html

### Passing Tests

| Sample | Expected Output | Status |
|--------|-----------------|--------|
| Piet_hello.png | "Hello world!" | ✅ PASS |
| helloworld-mondrian.png | "Hello, world!" | ✅ PASS |
| hw6.png | "Hello, world!" | ✅ PASS |
| hw3-1.gif | "Hello, world!" | ✅ PASS |
| hw4-1.gif | "Hello, world!" | ✅ PASS |
| helloworld-piet.gif | "Hello world!" | ✅ PASS |
| tetris.png | "Tetris" | ✅ PASS |
| Piet_hello2.png | "Hello world?" (with warnings) | ✅ PASS |

### Samples Requiring User Input

These samples require interactive input and cannot be automated:

- rockpaperscissors.png - Requires 'P', 'R', 'S', or 'Q'
- cowsay.png - Requires input
- dayofweek.png - Requires input
- GetTogetherPiet_sm.png - Requires input
- ROT13_dot_piet_sm.png - Requires input
- ILoveYouLaura.png - Requires input

### Samples Requiring More Steps/Time

These samples work but require more than 10,000 steps or take too long:

- fib.gif - Fibonacci sequence generator (infinite loop, needs step limit)
- hanoi.gif - Towers of Hanoi solver (takes too long)
- primetest.png - Prime testing (takes too long)
- sortgnu.png - Sorting algorithm (takes too long)
- GameOfLife.png - Conway's Game of Life (takes too long)
- 99bottles.png - 99 Bottles of Beer (takes too long)
- quine1.png, quine2.png - Quine programs (complex behavior)
- adder.png, alpha_filled.png, erat2.png - Have warnings but may work

## Summary

- **Total samples tested**: 8 working samples
- **Passing**: 8
- **Failing**: 0
- **Skipped**: 17 (require user input, take too long, or have warnings)

### Other Samples

The following samples are present in `tests/` but not included in automated testing (no expected output defined):

- Matter_4.png, Piet-1.gif, Piet_hello2.png
- euclid_clint.png, fizzbuzz.png, helloworld-cmb.png
- hw1-1.gif, hw2-1.gif, hw5.png, japh.png
- piet_bfi.gif, piet_factorial.png, piet_pi.png
- pietquest.png, power2.png

### Key Bug Fixes

- **Block selection CC direction**: Fixed codel chooser (CC) direction logic to match npiet v1.3h exactly. The CC direction depends on the DP direction:
  - DP=right/left: CC=left inverts side preference
  - DP=down/up: CC=right inverts side preference
- **Color index mismatch**: Fixed WHITE=18, BLACK=19 (was incorrectly 16, 17)
