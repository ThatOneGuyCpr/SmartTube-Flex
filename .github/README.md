# SmartTube-Flex

An unofficial fork of [SmartTube](https://github.com/yuliskov/SmartTube) for Android TV with a redesigned interface. The player engine, YouTube support and settings come from SmartTube, by Yuriy Liskov and contributors, under the [MIT license](../LICENSE). Please report Flex problems here, not to SmartTube.

It installs next to the official app and updates itself from this repo's [releases](https://github.com/ThatOneGuyCpr/SmartTube-Flex/releases).

## How it stays current

The [Flex workflow](workflows/flex.yml) checks for a new SmartTube version every day, merges it, builds it and publishes a release. If the merge or the build fails, nothing is published and the last good release stays up.

Don't use GitHub's **Sync fork** button: its "discard commits" option would erase the Flex changes. To check for an update right away, run the workflow by hand from the Actions tab.

## Where things are

- `smarttubetv/flex.gradle`: app ID and version
- `smarttubetv/src/stflex/`: Flex's name, icons and update address
- `.github/flex/`: sync, check and release scripts. `upstream` records the SmartTube commit Flex contains.
