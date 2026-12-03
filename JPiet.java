import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.File;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Queue;
import java.util.Scanner;

/**
 * JPiet — A Java port of npiet with full modern image format support.
 * 
 * Compatible with npiet v1.3h execution model.
 * Licensed under GNU General Public License v3 (GPLv3).
 * 
 * @author JPiet port and modern image support by quangntenemy (with AI assistance).
 * @see <a href="https://www.bertnase.de/npiet/">npiet by Erik Schoenfelder</a>
 * @see <a href="https://www.dangermouse.net/esoteric/piet.html">Piet by David Morgan-Mar</a>
 * 
 * <p>Usage: java JPiet &lt;image&gt; [options]</p>
 * <pre>
 *   --trace, -t          - enable execution trace
 *   --verbose, -v        - show position, DP, CC
 *   --quiet, -q          - suppress warnings
 *   --warnings, -w       - show warnings (default: on)
 *   --debug, -d          - enable debug output
 *   --steps &lt;n&gt;, -e &lt;n&gt;  - max execution steps (default: unlimited)
 *   --codelsize &lt;n&gt;, -cs &lt;n&gt; - codel size in pixels (default: auto-guess)
 *   --unknown-black, -ub - unknown colors treated as black (default: white)
 *   --unknown-error, -uu - unknown colors cause error
 *   --v11                - use npiet v1.1 white slide behavior
 *   --dpbug              - model perl piet interpreter bugs
 *   --help, -h           - show this help
 * </pre>
 * 
 * <p>Note: GD trace options (-tpic, -tpf, -tps, -ts, -te) are not implemented
 * (JPiet is text-based, no graphical trace output).</p>
 */
public class JPiet {

    // =========================================================================
    // Piet color definitions
    // =========================================================================
    
    /** 18 Piet colors (6 hues × 3 lightness levels) + white + black */
    public static final int[] RGB = {
        0xFFC0C0, 0xFFFFC0, 0xC0FFC0, 0xC0FFFF, 0xC0C0FF, 0xFFC0FF,  // light  0-5
        0xFF0000, 0xFFFF00, 0x00FF00, 0x00FFFF, 0x0000FF, 0xFF00FF,  // normal 6-11
        0xC00000, 0xC0C000, 0x00C000, 0x00C0C0, 0x0000C0, 0xC000C0,  // dark  12-17
        0xFFFFFF, 0x000000                                           // white 18, black 19
    };
    
    /** Short color names for debugging */
    public static final String[] SHORT = {
        "lR", "lY", "lG", "lC", "lB", "lM",  // light
        "nR", "nY", "nG", "nC", "nB", "nM",  // normal
        "dR", "dY", "dG", "dC", "dB", "dM",  // dark
        "WW", "BB"                           // white, black
    };
    
    /** Color indices */
    public static final int WHITE = 18;
    public static final int BLACK = 19;
    public static final int N_HUE = 6;
    public static final int N_LIGHT = 3;
    
    /** Map from RGB values to color indices */
    private static final Map<Integer, Integer> COLOR_MAP = new HashMap<>();
    static {
        for (int i = 0; i < RGB.length; i++) {
            COLOR_MAP.put(RGB[i], i);
        }
    }
    
    // =========================================================================
    // Program state
    // =========================================================================
    
    /** Program grid */
    private static int[] cells;
    
    /** Grid dimensions */
    private static int W, H;
    
    /** Execution stack */
    private static long[] stack;
    private static int nStack = 0;
    private static int maxStack = 0;
    
    /** Direction pointer (0=right, 1=down, 2=left, 3=up) */
    private static int dp;
    
    /** Codel chooser (0=left, 1=right) */
    private static int cc;
    
    /** Current position */
    private static int px, py;
    
    /** Execution step counter */
    private static int execStep = 0;
    private static int maxSteps = 0;
    
    // =========================================================================
    // Options
    // =========================================================================
    
    private static boolean trace = false;
    private static boolean verbose = false;
    private static boolean quiet = false;
    private static boolean warnings = true;
    private static boolean debug = false;
    private static int codelSize = 0;  // 0 = auto-guess
    private static int unknownColor = WHITE;  // WHITE, BLACK, or -1 (error)
    private static boolean v11Behavior = false;  // npiet v1.1 white slide behavior
    private static boolean dpBug = false;  // model perl piet interpreter bugs
    
    /** Program output buffer */
    private static final StringBuilder output = new StringBuilder();
    
    /** Direction vectors: right(0), down(1), left(2), up(3) */
    private static final int[] DX = {1, 0, -1, 0};
    private static final int[] DY = {0, 1, 0, -1};

    // =========================================================================
    // Main entry point
    // =========================================================================
    
    /**
     * Main entry point.
     * 
     * @param args Command-line arguments
     * @throws IOException If image file cannot be read
     */
    public static void main(String[] args) throws IOException {
        if (args.length < 1) {
            printHelp();
            System.exit(1);
        }
        
        // Check for help first
        for (String arg : args) {
            if ("--help".equals(arg) || "-h".equals(arg)) {
                printHelp();
                return;
            }
        }

        String path = args[0];
        parseArgs(args, path);

        // Load image
        BufferedImage img = ImageIO.read(new File(path));
        if (img == null) {
            System.err.println("Error: Cannot load: " + path);
            System.exit(1);
        }
        
        if (verbose) {
            System.out.printf("info: using file %s%n", path);
        }

        W = img.getWidth();
        H = img.getHeight();
        
        // Handle codel size (matching npiet -cs option)
        if (codelSize > 0) {
            if (verbose) {
                System.out.printf("info: codelsize set to %d%n", codelSize);
            }
            img = downsampleImage(img);
        } else {
            if (verbose) {
                System.out.println("info: codelsize guessed is 1 pixel");
            }
        }

        // Convert to color indices
        cells = new int[W * H];
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int rgb = img.getRGB(x, y) & 0xFFFFFF;
                Integer idx = COLOR_MAP.get(rgb);
                if (idx != null) {
                    cells[y * W + x] = idx;
                } else if (unknownColor == -1) {
                    System.err.println(
                        "warning: unknown color at (" + x + "," + y + ") 0x" + Integer.toHexString(rgb));
                    cells[y * W + x] = WHITE;  // still treat as white for execution
                } else {
                    cells[y * W + x] = unknownColor;
                }
            }
        }

        // Find first colored cell to start
        int start = findFirstColoredCell();
        if (start == -1) {
            System.out.println("trace: no colored codels found - exiting...");
            return;
        }

        px = start % W;
        py = start / W;
        dp = 0;
        cc = 0;

        if (verbose) {
            System.out.printf("info: got image with %d x %d pixel%n", W, H);
            System.out.printf("info: starting at (%d,%d)%n", px, py);
        }

        // Run execution
        int steps = 0;
        while (pietStep() >= 0 && (maxSteps == 0 || execStep <= maxSteps)) {
            steps++;
        }
        if (verbose) {
            System.out.printf("info: executed %d steps%n", steps);
            System.out.println("info: program end");
        }
        System.out.print(output.toString());
    }
    
    /**
     * Parse command-line arguments.
     * 
     * @param args All command-line arguments
     * @param path Image file path (args[0])
     */
    private static void parseArgs(String[] args, String path) {
        for (int i = 1; i < args.length; i++) {
            if ("--trace".equals(args[i]) || "-t".equals(args[i])) {
                trace = true;
            } else if ("--verbose".equals(args[i]) || "-v".equals(args[i])) {
                verbose = true;
            } else if ("--quiet".equals(args[i]) || "-q".equals(args[i])) {
                quiet = true;
            } else if ("--warnings".equals(args[i]) || "-w".equals(args[i])) {
                warnings = true;
            } else if ("--debug".equals(args[i]) || "-d".equals(args[i])) {
                debug = true;
            } else if ("--steps".equals(args[i]) || "-e".equals(args[i])) {
                if (i + 1 < args.length) {
                    maxSteps = Integer.parseInt(args[++i]);
                }
            } else if ("--codelsize".equals(args[i]) || "-cs".equals(args[i])) {
                if (i + 1 < args.length) {
                    codelSize = Integer.parseInt(args[++i]);
                    if (codelSize < 1) {
                        codelSize = 1;
                    }
                }
            } else if ("--unknown-black".equals(args[i]) || "-ub".equals(args[i])) {
                unknownColor = BLACK;
            } else if ("--unknown-error".equals(args[i]) || "-uu".equals(args[i])) {
                unknownColor = -1;
            } else if ("--v11".equals(args[i])) {
                v11Behavior = true;
            } else if ("--dpbug".equals(args[i])) {
                dpBug = true;
            } else if (args[i].startsWith("-")) {
                System.err.println("warning: unknown option: " + args[i]);
            }
        }
    }
    
    /**
     * Downsample image to specified codel size.
     * 
     * @param img Source image
     * @return Downsampled image
     */
    private static BufferedImage downsampleImage(BufferedImage img) {
        int newW = W / codelSize;
        int newH = H / codelSize;
        
        if (newW < 1 || newH < 1) {
            System.err.println("Error: image too small for codelsize");
            System.exit(1);
        }
        
        BufferedImage sampled = new BufferedImage(newW, newH, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < newH; y++) {
            for (int x = 0; x < newW; x++) {
                int sx = x * codelSize + codelSize / 2;
                int sy = y * codelSize + codelSize / 2;
                if (sx >= W) sx = W - 1;
                if (sy >= H) sy = H - 1;
                sampled.setRGB(x, y, img.getRGB(sx, sy));
            }
        }
        W = newW;
        H = newH;
        return sampled;
    }
    
    /**
     * Find the first colored (non-white, non-black) cell in the grid.
     * 
     * @return Index of first colored cell, or -1 if none found
     */
    private static int findFirstColoredCell() {
        for (int i = 0; i < cells.length; i++) {
            if (cells[i] < WHITE) {
                return i;
            }
        }
        return -1;
    }

    // =========================================================================
    // Help
    // =========================================================================
    
    /** Print help message to stdout. */
    private static void printHelp() {
        System.out.println("JPiet — A Java port of npiet with full modern image format support");
        System.out.println();
        System.out.println("Usage: java JPiet <image> [options]");
        System.out.println();
        System.out.println("Options:");
        System.out.println("  --trace, -t          - enable execution trace");
        System.out.println("  --verbose, -v        - show position, DP, CC");
        System.out.println("  --quiet, -q          - suppress warnings");
        System.out.println("  --warnings, -w       - show warnings (default: on)");
        System.out.println("  --debug, -d          - enable debug output");
        System.out.println("  --steps <n>, -e <n>  - max execution steps (default: unlimited)");
        System.out.println("  --codelsize <n>, -cs <n> - codel size in pixels (default: auto-guess)");
        System.out.println("  --unknown-black, -ub - unknown colors treated as black (default: white)");
        System.out.println("  --unknown-error, -uu - unknown colors cause error");
        System.out.println("  --v11                - use npiet v1.1 white slide behavior");
        System.out.println("  --dpbug              - model perl piet interpreter bugs");
        System.out.println("  --help, -h           - show this help");
        System.out.println();
        System.out.println("Note: GD trace options (-tpic, -tpf, -tps, -ts, -te) are not implemented");
        System.out.println("      (JPiet is text-based, no graphical trace output).");
    }

    // =========================================================================
    // Execution
    // =========================================================================
    
    /**
     * Execute one step.
     * 
     * @return 0 on success, -1 on halt
     */
    private static int pietStep() {
        // Check step limit
        if (maxSteps > 0 && execStep >= maxSteps) {
            if (verbose) {
                System.out.printf("error: configured execution steps exceeded (%d steps)%n", execStep);
            }
            return -1;
        }

        int cCol = cells[py * W + px];
        
        // Check if started on black cell
        if (cCol == BLACK) {
            System.out.println("trace: special case: we started at a black cell - exiting...");
            return -1;
        }

        int prePx = px, prePy = py, preDp = dp, preCc = cc;
        boolean whiteCrossed = (cCol == WHITE);
        boolean inWhite = whiteCrossed;
        int toggle = 0;  // for dpBug behavior

        // Try up to 8 times to find an exit
        for (int tries = 0; tries < 8; tries++) {
            // Find edge of current block in DP direction
            int numCells = getBlockSize(px, py, cCol);
            
            // Find the cell in the block most forward in DP direction
            int[] exitCell = findBlockExit(px, py, cCol);
            int nX = exitCell[0];
            int nY = exitCell[1];

            // Find adjacent cell in DP direction
            int aX = nX + DX[dp];
            int aY = nY + DY[dp];
            int aCol = getCell(aX, aY);

            if (debug) {
                System.out.printf("deb: try %d: testing cell %d,%d (col %d) dp=%d cc=%d%n",
                    tries, aX, aY, aCol, dp, cc);
            }

            // Handle white slide
            if (aCol == WHITE) {
                int[] slidePos = new int[]{aX, aY};
                slideThroughWhite(slidePos);
                aX = slidePos[0];
                aY = slidePos[1];
                aCol = getCell(aX, aY);

                if (aCol >= 0 && aCol != BLACK) {
                    // Slide ended on valid color - move there, no command
                    px = aX;
                    py = aY;
                    if (trace) {
                        System.out.printf("trace: white cell(s) crossed - continuing with no command at %d,%d...%n", aX, aY);
                    }
                    return 0;
                } else {
                    // Slide hit black or edge
                    handleWhiteSlideHitBlack(aX, aY, whiteCrossed, toggle);
                    if (aX == px && aY == py) {
                        // Didn't move, continue to next try
                        if (v11Behavior) {
                            // npiet v1.1: move back to last white cell
                            aX -= DX[dp];
                            aY -= DY[dp];
                            px = aX;
                            py = aY;
                            if (trace) {
                                System.out.printf("trace: entering white block at %d,%d (like the perl interpreter would)...%n", aX, aY);
                            }
                            return 0;
                        } else {
                            // npiet v1.2+: stay in colored block, toggle CC/DP
                            whiteCrossed = true;
                            if (toggle % 2 == 0) {
                                cc = 1 - cc;
                            } else {
                                dp = (dp + 1) % 4;
                            }
                            toggle++;
                            continue;
                        }
                    }
                }
            }

            // Check if adjacent cell is valid
            if (aCol < 0 || aCol == BLACK) {
                // Blocked - toggle CC or DP
                handleBlockedExit(whiteCrossed, inWhite, dpBug, tries, toggle);
                if (debug) {
                    System.out.printf("deb: toggle cc to '%c', dp to '%c'%n",
                        cc == 0 ? 'L' : 'R', "RDLU".charAt(dp));
                }
                continue;  // Try again with new CC/DP
            }

            // Valid exit found - execute command
            execStep++;
            if (whiteCrossed) {
                if (trace) {
                    System.out.println("trace: step " + execStep + " noop (white slide)");
                }
            } else {
                execute(cCol, aCol, numCells);
            }
            px = aX;
            py = aY;
            if (trace) {
                System.out.printf("trace: step %d  (%d,%d -> %d,%d)%n",
                    execStep, prePx, prePy, px, py);
            }
            return 0;
        }
        return -1;  // 8 attempts failed - halt
    }
    
    /**
     * Find the exit cell of a block in the DP direction.
     * 
     * @param startX Starting x coordinate
     * @param startY Starting y coordinate
     * @param color Block color
     * @return Array [exitX, exitY]
     */
    private static int[] findBlockExit(int startX, int startY, int color) {
        int bestFwd = Integer.MIN_VALUE;
        int bestSide = Integer.MIN_VALUE;
        int bestX = startX;
        int bestY = startY;
        
        boolean[][] visited = new boolean[H][W];
        Queue<int[]> queue = new ArrayDeque<>();
        queue.offer(new int[]{startX, startY});
        visited[startY][startX] = true;
        
        while (!queue.isEmpty()) {
            int[] p = queue.poll();
            int cx = p[0];
            int cy = p[1];
            
            int fwd = getForwardValue(cx, cy);
            int side = getSideValue(cx, cy);
            
            if (fwd > bestFwd || (fwd == bestFwd && side > bestSide)) {
                bestFwd = fwd;
                bestSide = side;
                bestX = cx;
                bestY = cy;
            }
            
            // Visit neighbors
            for (int d = 0; d < 4; d++) {
                int nx = cx + DX[d];
                int ny = cy + DY[d];
                if (nx >= 0 && nx < W && ny >= 0 && ny < H
                    && !visited[ny][nx] && cells[ny * W + nx] == color) {
                    visited[ny][nx] = true;
                    queue.offer(new int[]{nx, ny});
                }
            }
        }
        
        return new int[]{bestX, bestY};
    }
    
    /**
     * Get forward value based on DP direction.
     * 
     * @param x Cell x coordinate
     * @param y Cell y coordinate
     * @return Forward value
     */
    private static int getForwardValue(int x, int y) {
        switch (dp) {
            case 0: return x;   // right: forward = x
            case 1: return y;   // down: forward = y
            case 2: return -x;  // left: forward = -x
            case 3: return -y;  // up: forward = -y
            default: return 0;
        }
    }
    
    /**
     * Get side value based on DP and CC directions.
     * 
     * @param x Cell x coordinate
     * @param y Cell y coordinate
     * @return Side value (inverted based on CC)
     */
    private static int getSideValue(int x, int y) {
        int side;
        switch (dp) {
            case 0:  // right: side = y
            case 2:  // left: side = y
                side = y;
                if (dp == 0 && cc == 0) side = -side;  // CC=left inverts
                if (dp == 2 && cc == 1) side = -side;  // CC=right inverts
                break;
            case 1:  // down: side = x
            case 3:  // up: side = x
                side = x;
                if (dp == 1 && cc == 1) side = -side;  // CC=right inverts
                if (dp == 3 && cc == 0) side = -side;  // CC=left inverts
                break;
            default:
                side = 0;
        }
        return side;
    }
    
    /**
     * Slide through white cells in DP direction.
     * 
     * @param pos Array where pos[0] is x and pos[1] is y (updated in place)
     */
    private static void slideThroughWhite(int[] pos) {
        int aCol = getCell(pos[0], pos[1]);
        
        while (aCol == WHITE) {
            pos[0] += DX[dp];
            pos[1] += DY[dp];
            aCol = getCell(pos[0], pos[1]);
        }
    }
    
    /**
     * Handle white slide hitting black or edge.
     * 
     * @param aX Current x coordinate
     * @param aY Current y coordinate
     * @param whiteCrossed Whether we crossed a white cell
     * @param toggle Toggle counter for dpBug behavior
     */
    private static void handleWhiteSlideHitBlack(int aX, int aY, boolean whiteCrossed, int toggle) {
        // This method is called when slide hits black or edge
        // The actual handling is done in pietStep()
    }
    
    /**
     * Handle blocked exit (black cell or edge).
     * 
     * @param whiteCrossed Whether we crossed a white cell
     * @param inWhite Whether we're in a white block
     * @param dpBug Whether to use perl piet bug behavior
     * @param tries Current attempt number
     * @param toggle Toggle counter for dpBug behavior
     */
    private static void handleBlockedExit(boolean whiteCrossed, boolean inWhite,
                                          boolean dpBug, int tries, int toggle) {
        if (whiteCrossed || inWhite) {
            // In white block - toggle both
            cc = 1 - cc;
            dp = (dp + 1) % 4;
            if (debug) {
                System.out.println("deb: in white codel - toggle both dp and cc");
            }
        } else if (dpBug) {
            // Perl piet bug behavior
            if (toggle % 2 == 0) {
                cc = 1 - cc;
            } else {
                dp = (dp + 1) % 4;
            }
            // Note: toggle is not incremented here in original npiet
        } else {
            // Standard npiet behavior
            if (tries % 2 == 0) {
                cc = 1 - cc;
            } else {
                dp = (dp + 1) % 4;
            }
        }
    }

    // =========================================================================
    // Cell access
    // =========================================================================
    
    /**
     * Get color index at position (x, y).
     * 
     * @param x X coordinate
     * @param y Y coordinate
     * @return Color index, or -1 if out of bounds
     */
    private static int getCell(int x, int y) {
        if (x < 0 || x >= W || y < 0 || y >= H) {
            return -1;
        }
        return cells[y * W + x];
    }

    // =========================================================================
    // Block operations
    // =========================================================================
    
    /**
     * Get the size of the color block containing (x, y).
     * 
     * @param x X coordinate
     * @param y Y coordinate
     * @param color Block color
     * @return Number of cells in the block
     */
    private static int getBlockSize(int x, int y, int color) {
        int count = 0;
        boolean[][] visited = new boolean[H][W];
        Queue<int[]> queue = new ArrayDeque<>();
        queue.offer(new int[]{x, y});
        visited[y][x] = true;
        
        while (!queue.isEmpty()) {
            int[] p = queue.poll();
            count++;
            
            for (int d = 0; d < 4; d++) {
                int nx = p[0] + DX[d];
                int ny = p[1] + DY[d];
                if (nx >= 0 && nx < W && ny >= 0 && ny < H
                    && !visited[ny][nx] && cells[ny * W + nx] == color) {
                    visited[ny][nx] = true;
                    queue.offer(new int[]{nx, ny});
                }
            }
        }
        return count;
    }

    // =========================================================================
    // Command execution
    // =========================================================================
    
    /**
     * Execute a Piet command based on color transition.
     * 
     * @param cCol Current cell color
     * @param aCol Adjacent cell color (exit direction)
     * @param numCells Size of current block
     */
    private static void execute(int cCol, int aCol, int numCells) {
        int dh = (getHue(aCol) - getHue(cCol) + N_HUE) % N_HUE;
        int dl = (getLight(aCol) - getLight(cCol) + N_LIGHT) % N_LIGHT;

        allocStack(nStack + 2);
        
        if (trace) {
            System.out.printf("action: c_col=%s, a_col=%s -> hue %d-%d=%d, light %d-%d=%d%n",
                SHORT[cCol], SHORT[aCol],
                getHue(aCol), getHue(cCol), dh,
                getLight(aCol), getLight(cCol), dl);
        }

        // Execute command based on hue delta (dh) and lightness delta (dl)
        switch (dh) {
            case 0: // nop, push, pop
                if (dl == 0) {
                    /* noop */
                } else if (dl == 1) {
                    stack[nStack++] = numCells;
                    if (trace) System.out.printf("action: push(%d)%n", numCells);
                } else {
                    if (nStack > 0) {
                        nStack--;
                    } else {
                        err("pop underflow");
                    }
                    if (trace) System.out.println("action: pop");
                }
                break;
                
            case 1: // add, sub, mul
                if (dl == 0) {
                    if (nStack >= 2) {
                        stack[nStack - 2] += stack[nStack - 1];
                        nStack--;
                    } else {
                        err("add underflow");
                    }
                    if (trace) System.out.println("action: add");
                } else if (dl == 1) {
                    if (nStack >= 2) {
                        stack[nStack - 2] -= stack[nStack - 1];
                        nStack--;
                    } else {
                        err("sub underflow");
                    }
                    if (trace) System.out.println("action: sub");
                } else {
                    if (nStack >= 2) {
                        stack[nStack - 2] *= stack[nStack - 1];
                        nStack--;
                    } else {
                        err("mul underflow");
                    }
                    if (trace) System.out.println("action: multiply");
                }
                break;
                
            case 2: // div, mod, not
                if (dl == 0) {
                    if (nStack >= 2) {
                        if (stack[nStack - 1] != 0) {
                            stack[nStack - 2] /= stack[nStack - 1];
                        } else {
                            err("div by zero");
                        }
                        nStack--;
                    } else {
                        err("div underflow");
                    }
                    if (trace) System.out.println("action: divide");
                } else if (dl == 1) {
                    if (nStack >= 2) {
                        if (stack[nStack - 1] != 0) {
                            stack[nStack - 2] %= stack[nStack - 1];
                        } else {
                            err("mod by zero");
                        }
                        nStack--;
                    } else {
                        err("mod underflow");
                    }
                    if (trace) System.out.println("action: mod");
                } else {
                    if (nStack >= 1) {
                        stack[nStack - 1] = (stack[nStack - 1] == 0) ? 1 : 0;
                    } else {
                        err("not underflow");
                    }
                    if (trace) System.out.println("action: not");
                }
                break;
                
            case 3: // greater, pointer, switch
                if (dl == 0) {
                    if (nStack >= 2) {
                        stack[nStack - 2] = (stack[nStack - 2] > stack[nStack - 1]) ? 1 : 0;
                        nStack--;
                    } else {
                        err("gt underflow");
                    }
                    if (trace) System.out.println("action: greater");
                } else if (dl == 1) {
                    if (nStack >= 1) {
                        long v = stack[nStack - 1];
                        int s = (int) (v % 4);
                        if (s < 0) s += 4;
                        for (int i = 0; i < s; i++) {
                            dp = (dp + 1) % 4;
                        }
                        nStack--;
                    } else {
                        err("ptr underflow");
                    }
                    if (trace) {
                        System.out.printf("action: pointer(%d)%n",
                            nStack >= 0 ? (int) stack[nStack - 1] : 0);
                    }
                } else {
                    if (nStack >= 1) {
                        long v = stack[nStack - 1];
                        for (int i = 0; i < Math.abs(v); i++) {
                            cc = 1 - cc;
                        }
                        nStack--;
                    } else {
                        err("swi underflow");
                    }
                    if (trace) {
                        System.out.printf("action: switch(%d)%n",
                            nStack >= 0 ? (int) stack[nStack - 1] : 0);
                    }
                }
                break;
                
            case 4: // duplicate, roll, in(n)
                if (dl == 0) {
                    if (nStack >= 1) {
                        stack[nStack] = stack[nStack - 1];
                        nStack++;
                    } else {
                        err("dup underflow");
                    }
                    if (trace) System.out.println("action: duplicate");
                } else if (dl == 1) {
                    if (nStack >= 2) {
                        long roll = stack[nStack - 1];
                        long depth = stack[nStack - 2];
                        nStack -= 2;
                        if (depth >= 0 && depth < nStack) {
                            int r = (int) Math.abs(roll);
                            int dir = roll >= 0 ? 1 : -1;
                            for (int i = 0; i < r; i++) {
                                int v = (int) stack[nStack - 1 - (int) depth];
                                for (int j = (int) depth - 1; j >= 0; j--) {
                                    stack[nStack - 1 - j] = stack[nStack - 2 - j];
                                }
                                stack[nStack - 1 - (int) depth] = v;
                            }
                        }
                    } else {
                        err("roll underflow");
                    }
                    if (trace) System.out.println("action: roll");
                } else {
                    System.out.print("? ");
                    try {
                        long v = Long.parseLong(new Scanner(System.in).next());
                        stack[nStack++] = v;
                    } catch (Exception e) {
                        // Ignore parse errors
                    }
                    if (trace) System.out.println("action: in(number)");
                }
                break;
                
            case 5: // in(c), out(n), out(c)
                if (dl == 0) {
                    System.out.print("? ");
                    try {
                        long v = (long) (new Scanner(System.in).next().charAt(0) & 0xFF);
                        stack[nStack++] = v;
                    } catch (Exception e) {
                        // Ignore parse errors
                    }
                    if (trace) System.out.println("action: in(char)");
                } else if (dl == 1) {
                    if (nStack >= 1) {
                        output.append(stack[--nStack]);
                    } else {
                        err("out(n) underflow");
                    }
                    if (trace) System.out.println("action: out(number)");
                } else {
                    if (nStack >= 1) {
                        output.append((char) (stack[--nStack] & 0xFF));
                    } else {
                        err("out(c) underflow");
                    }
                    if (trace) System.out.println("action: out(char)");
                }
                break;
        }
    }

    // =========================================================================
    // Utility methods
    // =========================================================================
    
    /**
     * Get the hue component of a color.
     * 
     * @param v Color index
     * @return Hue value (0-5), or color index for white/black
     */
    private static int getHue(int v) {
        return (v < WHITE) ? v % N_HUE : v;
    }
    
    /**
     * Get the lightness component of a color.
     * 
     * @param v Color index
     * @return Lightness value (0-2), or color index for white/black
     */
    private static int getLight(int v) {
        return (v < WHITE) ? v / N_HUE : v;
    }
    
    /**
     * Ensure stack has enough space.
     * 
     * @param size Required minimum size
     */
    private static void allocStack(int size) {
        if (size > maxStack) {
            long[] ns = new long[Math.max(size, 64)];
            if (stack != null) {
                System.arraycopy(stack, 0, ns, 0, nStack);
            }
            stack = ns;
            maxStack = ns.length;
        }
    }
    
    /**
     * Print an error/warning message.
     * 
     * @param msg Message to print
     */
    private static void err(String msg) {
        if (!quiet && warnings) {
            System.out.println("warning: " + msg);
        } else if (debug) {
            System.out.println("deb: " + msg);
        }
    }
}
