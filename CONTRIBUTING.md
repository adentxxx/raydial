# Contributing

English and Russian are both fine. / Можно писать по-русски и по-английски.

## Where to write

| You have | Go to |
|---|---|
| A result from your device | [Device report](https://github.com/adentxxx/raydial/issues/new?template=device-report.yml) |
| A bug | [Bug report](https://github.com/adentxxx/raydial/issues/new?template=bug.yml) |
| An idea, a question, a design | [Discussions](https://github.com/adentxxx/raydial/discussions) |
| Code | A pull request |

## Pull requests

1. For anything bigger than a small fix, open a discussion first. It saves you work if the idea does not fit.
2. Fork the repository and make a branch, for example `feature/simple-background`.
3. Build and test: `bash build.sh` (Ubuntu or WSL, the packages are listed at the top of the file). The tests run by themselves.
4. Try it on a real device if you can, and say which one.
5. Add a line under "Unreleased" in `CHANGELOG.md` if users will notice the change.
6. Open a pull request into `main`. One change per pull request. A video or screenshot helps if it is visible on the screen.

The owner, [@adentxxx](https://github.com/adentxxx), decides what is merged. A "no" is about the project's direction, not about you: your fork is welcome to go its own way.

## What fits Raydial

- **Calm.** Nothing blinks, advertises or asks for attention.
- **Fast on cheap boxes.** If it costs frames, it needs a reason.
- **No permissions and no internet.** This will not change.
- **Few settings.** A good default is better than a switch.

## Code

- Logic goes to classes without Android (`Ui`, `Rays`, `Defaults`), with a test in `test/UiTest.java`.
- No libraries.
- New text goes to `values/strings.xml` and `values-ru/strings.xml`. Other languages are welcome: copy the file to `values-xx`.
- If the design changes, update `docs/SDD.md`.
- Never commit built files or signing keys: the build stops if it finds them.
- Change `raydial.sh` and `raydial.ps1` together.

By contributing you agree that your code is released under the MIT license.
