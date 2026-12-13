# Zircon

![Zircon](https://cdn.modrinth.com/data/xffZgMU2/images/c8e46535607a5f9a565635f8eec3ce87a33565f2.png)

Zircon is a lightweight Fabric performance mod focused on reducing temporary object allocations and stream wrapper overhead during Minecraft network packet serialization and deserialization.

## Optimizations
- **Direct NBT Packet Stream I/O:** Replaces vanilla `ByteBufOutputStream`, `ByteBufInputStream`, and `DataOutputStream` wrappers in `PacketByteBuf` (`FriendlyByteBuf` on 26.2) `writeNbt` and `readNbt` with `ThreadLocal`-reused `DataOutput` / `DataInput` implementations backed directly by Netty `ByteBuf`, including zero-allocation ASCII `writeUTF` / `readUTF` fast paths.
- **Allocation-Free BitSet & `long[]` Packet Helpers:** Writes `BitSet` and fixed-size `BitSet` packet fields directly to Netty `ByteBuf` without allocating intermediate `long[]` or `byte[]` copies, decodes small fixed `BitSet` values (`<= 64` bits) without `byte[]` allocations, and pre-ensures buffer capacity for `long[]` writes.
- **Conflict-Aware Mixin Loading:** Uses `ZirconMixinPlugin` (`IMixinConfigPlugin`) to selectively disable individual Mixins when a known conflicting mod is present.

## Compatibility
- Preserves vanilla wire format, validation exceptions, and gameplay behavior.
- Designed to complement **Krypton**: avoids modifying Netty pipeline handlers, compression, encryption, `VarInts`, or `StringEncoding`.
- Works on both client and server (`environment: *`).

## Supported Versions & Requirements
- **1.21.x JAR (`Zircon-1.21.x-1.0.0.jar`):** Minecraft `1.21` – `1.21.11`, Fabric Loader `>=0.16.0`, Java `21+`
- **26.2 JAR (`Zircon-26.2-1.0.0.jar`):** Minecraft `26.2`, Fabric Loader `>=0.20.1`, Java `25+`

> **Note:** Performance gains depend on packet workload and have not been independently benchmarked.

More optimizations are planned.
Github: https://github.com/cassablanca0/zircon
Discord: cassablanca0_
