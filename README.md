![Zircon](https://cdn.modrinth.com/data/xffZgMU2/images/c8e46535607a5f9a565635f8eec3ce87a33565f2.png)

# Zircon

Zircon is a lightweight Fabric performance mod that reduces avoidable temporary allocations and stream-wrapper overhead in selected Minecraft packet serialization paths.

## Optimizations

- **Direct NBT packet I/O:** Replaces stream wrappers used by `PacketByteBuf` (`FriendlyByteBuf` on Minecraft 26.2) for NBT reads and writes with reusable `DataInput` / `DataOutput` implementations backed directly by Netty `ByteBuf`. The ASCII `writeUTF` path writes directly to the buffer; the ASCII `readUTF` path avoids intermediate byte and character arrays, though the returned `String` is still allocated.
- **Direct BitSet and `long[]` serialization:** Writes BitSet and fixed-size BitSet fields directly to Netty `ByteBuf`, avoiding intermediate `long[]` or `byte[]` copies. Small fixed BitSets (up to 64 bits) can also be decoded without an intermediate byte array. Long-array writes reserve buffer capacity before writing.
- **Conflict-aware mixin loading:** Uses `ZirconMixinPlugin` to selectively disable individual mixins when a known conflicting mod is present.

## Benchmarks

Measured with JMH 1.37 and `-prof gc` on an **Intel Core i3-12100F**, JDK 26.0.1, Minecraft 1.21.1. Vanilla and Zircon 1.1.0 results below were measured in the same run using 3 forks, 5 warmup iterations, and 10 measurement iterations (1 second each).

| Operation | Vanilla | Zircon 1.1.0 | Impact |
|---|---:|---:|---|
| `writeNbt` (compound + list + array) | `1024.9 ns/op` (`160 B/op`) | `785.1 ns/op` (`~0 B/op`) | **~100% fewer measured allocations; 23.4% lower latency** |
| `readNbt` (compound + list + array) | `742.1 ns/op` (`4048 B/op`) | `780.0 ns/op` (`4016 B/op`) | `32 B/op` fewer allocations; measured latency was 5.1% higher, but the result is inconclusive within measurement uncertainty |
| `writeBitSet` (128-bit) | `12.80 ns/op` (`32 B/op`) | `15.24 ns/op` (`~0 B/op`) | **~100% fewer measured allocations**; measured latency was 19.0% higher |
| `writeFixedBitSet` (24-bit) | `17.01 ns/op` (`48 B/op`) | `6.62 ns/op` (`~0 B/op`) | **~100% fewer measured allocations; 61.1% lower latency** |

These are isolated microbenchmark results, not guarantees of equivalent improvements in a complete game or server workload. In particular, `readNbt` was not changed in 1.1.0, and the measured `writeBitSet` path reduces allocations but was slower in this benchmark. Results may vary depending on hardware, JVM, and workload.

## Compatibility

- Preserves the vanilla packet wire format and intended gameplay behavior.
- Designed to complement **Krypton** without overlapping its Netty pipeline, compression, encryption, `VarInts`, or `StringEncoding` optimizations.
- Supports both client and server environments.

## Supported Versions & Requirements

- **Minecraft 1.21.1–1.21.11** — Fabric Loader `>=0.16.0`, Java `21+`  
  JAR: `Zircon-1.21.x-1.1.0.jar`
- **Minecraft 26.2** — Fabric Loader `>=0.20.1`, Java `25+`  
  JAR: `Zircon-26.2-1.1.0.jar`

More optimizations are planned.

Modrinth: https://modrinth.com/mod/zircon-cassablanca00
Discord: `cassablanca0_`
