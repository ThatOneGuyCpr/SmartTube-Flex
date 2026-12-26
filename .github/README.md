# SmartTube+

An unofficial fork of [SmartTube](https://github.com/yuliskov/SmartTube) for Android TV with a redesigned interface. The player engine, YouTube support and settings come from SmartTube, by Yuriy Liskov and contributors, under the [MIT license](../LICENSE). Please report Flex problems here, not to SmartTube.

It installs next to the official app and updates itself from this repo's [releases](https://github.com/ThatOneGuyCpr/SmartTube-Flex/releases).

## How it stays current

The [Flex workflow](workflows/flex.yml) checks for a new SmartTube version every day, merges it, builds it, tries it on several emulators at once and publishes a release. That leaves out only the two tests that depend on how fast YouTube answers. If any of that fails, nothing is published and the last good release stays up.

SmartTube's code is built apart from the signing key. An update that brings new libraries, permissions or build changes waits until it's approved: a comment on the latest commit says what's new and gives a code, which goes into **Run workflow** on the Actions tab.

Changes to Flex itself are tried on a `flex-*` branch first. Code that passed every test there is released right away. Anything else goes through all of them before it's released.

Don't use GitHub's **Sync fork** button: its "discard commits" option would erase the Flex changes. To check for an update right away, run the workflow by hand from the Actions tab.

## Where things are

- `smarttubetv/flex.gradle`: app ID and version
- `smarttubetv/src/stflex/`: everything Flex adds: the home screen, Customize home, colors, name and icons
- `smarttubetv/src/androidTestStflex/`: the emulator test. On `flex-*` branches it leaves its pictures on the `flex-screens` branch. `[tests: dayNight screens]` in the commit message runs just those.
- `.github/flex/`: sync, check, test and release scripts. `upstream` records the SmartTube commit Flex contains.
- `smarttubetv/src/stflex/res/values-mcc999/`: the colors of the light look. `FlexDay` decides when it's on.

City positions, used for sunrise and sunset, come from [GeoNames](https://www.geonames.org), CC BY 4.0. The times are worked out on the TV; nothing is sent anywhere.
