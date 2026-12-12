# TACZ 26.3 port: server -> client payload layouts (this port, `tacz` 1.0.2+mc26.3)

Channel ids are the same `tacz:` ids as 1.21.1. `ItemStack` below means the **vanilla 26.3 codec**, not the 1.21.1 one:

    ItemStack (optional) = VarInt count (<=0 => empty, nothing follows)
                           VarInt item registry id         <- the *client's* id (26.3 numbering + synced mod entries)
                           VarInt addedCount, VarInt removedCount
                           addedCount  x { VarInt componentTypeId, value }   (26.3 component registry ids; custom_data = 0, value = network NBT compound)
                           removedCount x { VarInt componentTypeId }
    ItemStack (non-optional) = same, but an empty stack is an error.

Everything else (`int` = 4 bytes big endian, `Identifier` = UTF string, VarInt, UTF) matches 1.21.1.

| payload | layout |
|---|---|
| server_gun_draw | int entityId, ItemStack? previous, ItemStack? current |
| server_gun_reload / melee / fire_select / shoot / fire | int shooterId, ItemStack (non-optional) |
| server_gun_finish_reload / fire_post | VarInt shooterId, ItemStack? |
| server_message_gun_unload, bullet_hit_block, ammo storage contents | see the `encode` method in the class of the same name |
| server_message_level_up | ItemStack, int level |
| server_message_sound | int entityId, Identifier gunId, Identifier displayId, UTF soundName, float volume, float pitch, int distance |
| server_update_entity_data | int entityId, VarInt n, n x DataEntry |
| server_sync_smith_recipes | VarInt n, n x (Identifier id, recipe) - 26.x clients get no recipes from vanilla, this is the only source |

Rules for a server that is not a real 1.21.x/26.x server: every VarInt registry id inside an ItemStack must be taken from the
target client's registries, and only component types that exist in the client's 26.3 registry may be written (custom_data = 0).
If the extra/missing byte count in a "was larger than I expected" kick is the size of the stacks, the stack was written
with the wrong version's codec.
