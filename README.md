# cljfx-calc

A desktop calculator in Clojure with [cljfx](https://github.com/cljfx/cljfx) (JavaFX), compiled with GraalVM `native-image` into a standalone executable for macOS, Linux, and Windows. Users don't need Java installed.

It supports decimal entry, sign changes, percentages, backspace, clear-entry, all-clear, the four arithmetic operations, chained calculations, and repeated equals.
Backspace can also edit a displayed result; editing cancels repeated equals.

![Calculator showing the result 5.5](screenshot.png)

## Requirements

- [Clojure CLI](https://clojure.org/guides/install_clojure).
- GraalVM 25 (it includes `native-image`). On macOS: `brew install --cask graalvm-jdk@25`.
- Linux: `build-essential zlib1g-dev libgtk-3-dev libxtst-dev libxxf86vm-dev libgl1-mesa-dev libpango1.0-dev xvfb`.
- Windows: Visual Studio 2022 Build Tools with the C++ workload.

## Usage

Run the calculator on the JVM:

```sh
clojure -M:run
```

Run the unit tests:

```sh
clojure -M:test
```

To test the JavaFX layout at multiple window sizes, run `clojure -M:test-ui`.
On headless Linux, use `xvfb-run -a clojure -M:test-ui`.

Build the native executable (`target/cljfx-calc`, or `target/cljfx-calc.exe` on Windows) with GraalVM as `JAVA_HOME`:

```sh
clojure -T:build native
```

On Linux, JavaFX starts while compiling, so it needs a display. Without one, use `xvfb-run -a clojure -T:build native`.

`native-image` only builds for the system it runs on: build on each operating system.

## Native smoke test

Missing native-image metadata only shows up at run time. Set `CLJFX_CALC_SMOKE_TEST` to have the executable enter a calculation, verify the result, and exit with 0 on success or 1 on failure:

```sh
CLJFX_CALC_SMOKE_TEST=1 target/cljfx-calc
```

On Windows, set `CLJFX_CALC_SMOKE_TEST=1` in the environment before launching `target\cljfx-calc.exe`.

## Project structure

- `src/calc/core`: pure calculator state transitions without JavaFX.
- `src/calc/infra/ui.clj`: the cljfx interface.
- `src/launcher/calc.clj`: entry point of the native executable. It starts JavaFX with `Application/launch` and loads the interface at run time.
- `build.clj`: AOT compiles the app and the cljfx components it uses, writes the reflection metadata Clojure needs and runs `native-image`. JavaFX is linked statically with [StaticFX](https://github.com/HebiRobotics/jfx-static-feature).

The GitHub Actions workflows (`.github/workflows/`) build the executable on macOS, Linux, and Windows and run the smoke test on each platform. On Linux, it also runs on clean Ubuntu 24.04 and Debian 12 containers without Java. Native images must be built on their target operating system.

## Contributing

Contributions are welcome! Please see the [contribution guidelines](https://git.andros.dev/andros/contribute) for instructions on how to submit issues or pull requests.
