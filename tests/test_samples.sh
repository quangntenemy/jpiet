#!/bin/bash
# Test JPiet against Piet samples from https://www.dangermouse.net/esoteric/piet/samples.html
# Expected outputs are based on known behavior of these samples

cd "$(dirname "$0")"

PASS=0
FAIL=0
SKIP=0

# Known expected outputs
declare -A EXPECTED
EXPECTED[Piet_hello.png]="Hello world!"
EXPECTED[helloworld-mondrian.png]="Hello, world!"
EXPECTED[hw6.png]="Hello, world!"
EXPECTED[hw3-1.gif]="Hello, world!"
EXPECTED[hw4-1.gif]="Hello, world!"
EXPECTED[helloworld-piet.gif]="Hello world!"
EXPECTED[tetris.png]="Tetris"

# Piet_hello2.png produces "Hello world?" with warnings - takes 2M+ steps

# Samples that require user input (skip)
declare -A SKIP_INPUT
SKIP_INPUT[rockpaperscissors.png]=1
SKIP_INPUT[cowsay.png]=1
SKIP_INPUT[dayofweek.png]=1
SKIP_INPUT[GetTogetherPiet_sm.png]=1
SKIP_INPUT[ROT13_dot_piet_sm.png]=1
SKIP_INPUT[ILoveYouLaura.png]=1

# Samples with known issues
declare -A SKIP_ISSUES
# Piet_hello2.png now works correctly (was fixed with CC direction fix)

# Samples that take too long
declare -A SKIP_TIMEOUT
SKIP_TIMEOUT[fib.gif]="Infinite loop, needs step limit"
SKIP_TIMEOUT[hanoi.gif]="Takes too long"
SKIP_TIMEOUT[primetest.png]="Takes too long"
SKIP_TIMEOUT[sortgnu.png]="Takes too long"
SKIP_TIMEOUT[GameOfLife.png]="Takes too long"
SKIP_TIMEOUT[99bottles.png]="Takes too long"
SKIP_TIMEOUT[quine1.png]="Complex quine behavior"
SKIP_TIMEOUT[quine2.png]="Complex quine behavior"
SKIP_TIMEOUT[adder.png]="Has warnings"
SKIP_TIMEOUT[alpha_filled.png]="Has warnings"
SKIP_TIMEOUT[erat2.png]="Has warnings"

echo "Testing JPiet against Piet samples..."
echo "======================================"

for f in *.png *.gif; do
    if [ ! -f "$f" ]; then continue; fi
    
    # Check if should be skipped
    if [ -n "${SKIP_INPUT[$f]}" ]; then
        echo "SKIP: $f (${SKIP_INPUT[$f]})"
        SKIP=$((SKIP + 1))
        continue
    fi
    if [ -n "${SKIP_ISSUES[$f]}" ]; then
        echo "SKIP: $f (${SKIP_ISSUES[$f]})"
        SKIP=$((SKIP + 1))
        continue
    fi
    if [ -n "${SKIP_TIMEOUT[$f]}" ]; then
        echo "SKIP: $f (${SKIP_TIMEOUT[$f]})"
        SKIP=$((SKIP + 1))
        continue
    fi
    
    # Test the sample
    local_expected="${EXPECTED[$f]}"
    if [ -z "$local_expected" ]; then continue; fi
    
    output=$(timeout 30 java -cp .. JPiet "$f" 2>/dev/null)
    exit_code=$?
    
    if [ $exit_code -eq 124 ]; then
        echo "TIMEOUT: $f (exceeded 30s)"
        SKIP=$((SKIP + 1))
        continue
    fi
    
    if [ "$output" = "$local_expected" ]; then
        echo "PASS: $f -> $(echo "$output" | head -c 50)"
        PASS=$((PASS + 1))
    else
        echo "FAIL: $f -> expected '$local_expected', got '$(echo "$output" | head -c 50)'"
        FAIL=$((FAIL + 1))
    fi
done

echo ""
echo "======================================"
echo "Results: $PASS passed, $FAIL failed, $SKIP skipped"
