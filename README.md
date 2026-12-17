# Zircon

![Zircon](https://cdn.modrinth.com/data/xffZgMU2/images/c8e46535607a5f9a565635f8eec3ce87a33565f2.png)

Zircon is a lightweight Fabric performance mod focused on reducing unnecessary allocations and repeated work during Minecraft network packet processing.

## What It Does
- **Direct NBT Packet Stream I/O:** Replaces vanilla `ByteBufOutputStream` / `ByteBufInputStream` and `DataOutputStream` wrappers in `PacketByteBuf.writeNbt` and `PacketByteBuf.readNbt` with `ThreadLocal`-reused `DataOutput` / `DataInput` implementations backed directly by Netty `ByteBuf`, including zero-allocation ASCII `writeUTF` / `readUTF` fast paths.
- **Allocation-Free BitSet Codecs:** Serializes packet `BitSet` and `long[]` values directly to Netty buffers, avoiding the temporary conversion arrays used by vanilla.
- **Conflict-Aware Mixin Loading:** Uses `ZirconMixinPlugin` to safely disable individual Mixins when a known conflicting mod is present.

## Compatibility
- Designed to complement **Krypton** without overlapping its Netty pipeline, compression, encryption, `VarInts`, or `StringEncoding` optimizations.
- Preserves vanilla protocol format and gameplay behavior.

## Requirements
- Minecraft `1.21.x` with Java `21`, or Minecraft `26.2` with Java `25`
- Fabric Loader `>=0.16.0` for Minecraft `1.21.x`; `>=0.20.1` for Minecraft `26.2`

### Notes
Zircon is still in its early stages. JMH benchmark results and measurement details are available in [`benchmarkssss.txt`](benchmarkssss.txt), and may vary depending on the workload.

More optimizations are planned.
Github: https://github.com/cassablanca0/zircon
Discord: cassablanca0_