## Minecraft 26.4 port (branch `26.4`)

This build needs the model library's `26.4` branch checked out next to it, in a folder named `sbm`:

```bash
git clone -b 26.4 https://github.com/kokofixcomputers/TACZ-Refabricated tacz
git clone -b 26.4 https://github.com/kokofixcomputers/SimpleBedrockModel-Fabric sbm
cd tacz && ./gradlew build -x test
```

The 26.3 port is on the `26.3` branch.

See `PORTING_STATUS.md` for what works and what is still missing.

## Timeless and Classics Zero: Refabricated

This mod is an unofficial Fabric port of [TaCZ](https://github.com/MCModderAnchor/TACZ).

**Note:**
- **This mod requires [Forge Config API Port](https://modrinth.com/mod/forge-config-api-port).**
- **You can install [Keybind Fix Plus](https://modrinth.com/mod/keybind-fix-plus) or similar mods to solve keybinding conflicts.**
- **<font color="red">If minecraft texts get changed to little squares after putting custom gunpacks, you can try to unzip the gunpack and then load the unzipped.</font>**
