![Zircon](https://cdn.modrinth.com/data/xffZgMU2/images/c8e46535607a5f9a565635f8eec3ce87a33565f2.png)

# Zircon

Zircon is a lightweight Fabric performance mod focused on reducing temporary object allocations and stream wrapper overhead during Minecraft network packet serialization and deserialization.

## Optimizations
- **Direct NBT Packet Stream I/O:** Replaces vanilla `ByteBufOutputStream`, `ByteBufInputStream`, and `DataOutputStream` wrappers in `PacketByteBuf` (`FriendlyByteBuf` on 26.2) `writeNbt` and `readNbt` with `ThreadLocal`-reused `DataOutput` / `DataInput` implementations backed directly by Netty `ByteBuf`, including zero-allocation ASCII `writeUTF` / `readUTF` fast paths.
- **Allocation-Free BitSet & `long[]` Packet Helpers:** Writes `BitSet` and fixed-size `BitSet` packet fields directly to Netty `ByteBuf` without allocating intermediate `long[]` or `byte[]` copies, decodes small fixed `BitSet` values (`<= 64` bits) without `byte[]` allocations, and pre-ensures buffer capacity for `long[]` writes.
- **Conflict-Aware Mixin Loading:** Uses `ZirconMixinPlugin` (`IMixinConfigPlugin`) to selectively disable individual Mixins when a known conflicting mod is present.

## Benchmarks

Measured with JMH 1.37 (`-prof gc`) on an **Intel Core i3-12100F** (JDK 26.0.1, Minecraft 1.21.1):

| Operation | Vanilla | Zircon | Impact |
|---|---|---|---|
| `writeNbt` (compound + list + array) | `1134.0 ns/op` (`160 B/op`) | `1018.2 ns/op` (`~0 B/op`) | **~100% fewer allocations**, ~10% faster |
| `readNbt` (compound + list + array) | `736.7 ns/op` (`4048 B/op`) | `936.3 ns/op` (`4016 B/op`) | `-32 B/op` (stream wrapper removed; `NbtCompound` objects still allocated) |
| `writeBitSet` (128-bit) | `13.2 ns/op` (`32 B/op`) | `15.6 ns/op` (`~0 B/op`) | **~100% fewer allocations** |
| `writeFixedBitSet` (24-bit) | `17.7 ns/op` (`48 B/op`) | `7.5 ns/op` (`~0 B/op`) | **~100% fewer allocations**, **2.4x faster** |

> **Note:** Zircon is actively evolving. Current benchmarks prioritize eliminating heap allocations to reduce Garbage Collector (GC) pressure, accepting minor throughput trade-offs in a few read/write paths. Future updates will focus on eliminating these remaining trade-offs to achieve superior performance across both allocation and raw speed. Real-world results may vary depending on the workload.

<details>
<summary><b>For Nerds (1.1.0 Beta Benchmarks)</b></summary>

<br>

Comparison of the **1.1.0 Beta** build against Vanilla and **1.0.1**, measured with JMH 1.37 (`-prof gc`) on an **Intel Core i3-12100F** (JDK 26.0.1, Minecraft 1.21.1):

| Operation | Vanilla | Zircon 1.0.1 | Zircon 1.1.0 Beta | Allocation & Speed Impact (1.1.0 Beta) |
|---|---|---|---|---|
| `writeNbt` (compound + list + array) | `1123.2 ns/op` (`160 B/op`) | `1018.2 ns/op` (`~0 B/op`) | `774.6 ns/op` (`~0 B/op`) | **~100% fewer allocations, 1.45x faster than vanilla** |
| `readNbt` (compound + list + array) | `824.0 ns/op` (`4048 B/op`) | `936.3 ns/op` (`4016 B/op`) | `817.9 ns/op` (`4016 B/op`) | `-32 B/op` (stream wrapper removed; `NbtCompound` objects still allocated) |
| `writeBitSet` (128-bit) | `14.0 ns/op` (`32 B/op`) | `15.6 ns/op` (`~0 B/op`) | `5.4 ns/op` (`~0 B/op`) | **~100% fewer allocations, 2.6x faster than vanilla** |
| `writeFixedBitSet` (24-bit) | `18.6 ns/op` (`48 B/op`) | `7.5 ns/op` (`~0 B/op`) | `7.6 ns/op` (`~0 B/op`) | **~100% fewer allocations, 2.4x faster than vanilla** |

*Note: 1.1.0 is currently a beta release; results reflect this beta build and may change before the stable 1.1.0 release.*


</details>



## Compatibility
- Preserves vanilla wire format, validation exceptions, and gameplay behavior.
- Designed to complement **Krypton**: avoids modifying Netty pipeline handlers, compression, encryption, `VarInts`, or `StringEncoding`.
- Works on both client and server (`environment: *`).

## Supported Versions & Requirements
- **1.21.x JAR (`Zircon-1.21.x-1.0.0.jar`):** Minecraft `1.21` – `1.21.11`, Fabric Loader `>=0.16.0`, Java `21+`
- **26.2 JAR (`Zircon-26.2-1.0.0.jar`):** Minecraft `26.2`, Fabric Loader `>=0.20.1`, Java `25+`


### Notes
Zircon is still in its early stages.

More optimizations are planned.
Modrinth: https://modrinth.com/mod/zircon-cassablanca00
Discord: cassablanca0_
