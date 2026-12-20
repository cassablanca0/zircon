# Zircon 1.2.0

Zircon is a lightweight Fabric performance and network optimization mod for Minecraft. It replaces selected vanilla packet-encoding and decoding paths with direct Netty `ByteBuf` implementations intended to reduce temporary allocations and repeated buffer-wrapper work.

The mod targets client-side Minecraft network packet processing, while the Fabric metadata declares the mod as usable in the general `*` environment.

## Features and Optimizations

### Direct NBT packet I/O

- Zircon intercepts `FriendlyByteBuf.writeNbt` and `FriendlyByteBuf.readNbt` for Minecraft 26.3.
- NBT writes and reads use reusable `ThreadLocal` `DirectByteBufDataOutput` and `DirectByteBufDataInput` implementations.
- The direct implementations are backed by Netty `ByteBuf` instead of `ByteBufOutputStream`, `ByteBufInputStream`, `DataOutputStream`, or `DataInputStream` wrappers.
- The NBT read/write paths preserve `NbtAccounter` behavior and convert I/O failures to `EncoderException` where the vanilla packet API requires it.

### Direct UTF encoding and decoding

- `writeUTF` writes the Modified UTF-8 length and bytes directly to the `ByteBuf`.
- ASCII writes use direct array or `ByteBufUtil.writeAscii` paths.
- Unicode writes use direct Modified UTF-8 encoding.
- UTF reads use direct buffer access, reusable scratch character buffers for typical strings, and a fast ASCII path.

### Direct BitSet and long-array codecs

- Dynamic `BitSet` values, fixed-size `BitSet` values, and `long[]` values are written directly to Netty buffers.
- The implementation avoids temporary conversion arrays and uses direct `setLong`, `setLongLE`, and remaining-byte writes.
- Fixed `BitSet` reads up to 64 bits use a compact direct-read implementation.
- Codec tests verify matching vanilla byte formats and round-trip behavior for heap and direct buffers.

### Compatibility-aware mixin loading

Zircon includes a mixin configuration plugin that detects loaded networking or optimization mods, including Krypton, RakNetify, ViaFabricPlus, PacketFixer, and C2ME. The monitored compatibility map contains no overlapping mixins, so the Zircon mixins remain active alongside these mods in the current configuration.

Protocol bytes and format compatibility are preserved where Zircon replaces the implemented packet methods.

## Benchmarks

The following JMH comparison covers Zircon 1.2.0 against vanilla Minecraft 26.3. These are microbenchmark results: they do not guarantee an equivalent in-game FPS increase or full-workload speedup.

| Operation | Vanilla 26.3 | Zircon 1.2.0 | Latency impact | Allocation impact |
|---|---|---|---|---|
| `writeNbt` (compound + list + long array) | `1152.4 ns/op` (`160,008 B/op`) | `803.5 ns/op` (`~0 B/op`) | **30.3% faster** | ~100% fewer allocations |
| `readNbt` (compound + list + long array) | `857.0 ns/op` (`4040 B/op`) | `969.9 ns/op` (`4008 B/op`) | **13.2% slower (regression)** | ~0.8% fewer allocations (-32 B/op) |
| `writeUtf` ASCII (`"minecraft:chest"`) | `30.7 ns/op` (`160,000 B/op`) | `14.2 ns/op` (`~0 B/op`) | **53.9% faster** | ~100% fewer allocations |
| `writeUtf` Unicode (`"café-日本語-🚀"`) | `48.1 ns/op` (`176,000 B/op`) | `32.4 ns/op` (`~0 B/op`) | **32.7% faster** | ~100% fewer allocations |
| `readUtf` ASCII | `35.2 ns/op` (`144,000 B/op`) | `21.6 ns/op` (`56,000 B/op`) | **38.7% faster** | 61% fewer allocations |
| `readUtf` Unicode | `61.8 ns/op` (`328,000 B/op`) | `35.8 ns/op` (`96,000 B/op`) | **42.1% faster** | 70.7% fewer allocations |
| `writeBitSet` (128-bit dynamic) | `14.8 ns/op` (`32,000 B/op`) | `16.2 ns/op` (`~0 B/op`) | **9.7% slower (regression)** | ~100% fewer allocations |
| `writeFixedBitSet` (24-bit) | `19.1 ns/op` (`48,000 B/op`) | `7.5 ns/op` (`~0 B/op`) | **60.9% faster** | ~100% fewer allocations |
| `readFixedBitSet` (24-bit) | `8.0 ns/op` (`72,000 B/op`) | `9.8 ns/op` (`48,000 B/op`) | **23.0% slower (regression)** | 33% fewer allocations |
| `writeLongArray` (37 longs) | `28.0 ns/op` (`~0 B/op`) | `8.9 ns/op` (`~0 B/op`) | **68.3% faster** | no significant change |
| `writeFixedSizeLongArray` (37 longs) | `26.6 ns/op` (`~0 B/op`) | `8.7 ns/op` (`~0 B/op`) | **67.2% faster** | no significant change |

Latency reduction is calculated as `(Vanilla ns/op - Zircon ns/op) / Vanilla ns/op * 100`. "`~0 B/op`" means the GC allocation profiler reported effectively zero bytes per operation.

### Zircon 1.2.0 JMH 99.9% confidence intervals

- `writeNbt`: `803.529 +/- 17.244 ns/op`, `0.006 +/- 0.001 B/op`
- `readNbt`: `969.921 +/- 40.832 ns/op`, `4008.007 +/- 0.001 B/op`
- `writeUtf` ASCII: `14.176 +/- 0.196 ns/op`, approximately `0 B/op`
- `writeUtf` Unicode: `32.351 +/- 4.618 ns/op`, approximately `0 B/op`
- `readUtf` ASCII: `21.590 +/- 2.068 ns/op`, `56,000 B/op`
- `readUtf` Unicode: `35.816 +/- 0.331 ns/op`, `96,000 B/op`
- `writeBitSet`: `16.243 +/- 0.503 ns/op`, approximately `0 B/op`
- `writeFixedBitSet`: `7.491 +/- 0.218 ns/op`, approximately `0 B/op`
- `readFixedBitSet`: `9.838 +/- 0.146 ns/op`, `48,000 B/op`
- `writeLongArray`: `8.870 +/- 0.392 ns/op`, approximately `0 B/op`
- `writeFixedSizeLongArray`: `8.741 +/- 0.660 ns/op`, approximately `0 B/op`

### Result classification

**Improvements:** `writeNbt`, ASCII and Unicode UTF writes, ASCII and Unicode UTF reads, `writeFixedBitSet`, `writeLongArray`, and `writeFixedSizeLongArray` were faster in this run.

**Regressions:** The benchmark recorded statistically significant regressions for `readNbt` (13.2% slower), dynamic `writeBitSet` (9.7% slower), and `readFixedBitSet` (23.0% slower). The confidence intervals did not overlap in this run.

**Inconclusive allocation change:** Both vanilla and Zircon long-array write benchmarks reported approximately zero allocations, so there was no significant allocation difference to classify.

Results can vary with system load, JVM, and workload. They are not a guarantee of equivalent gains in a real Minecraft session.

## Benchmark Methodology

- **Comparison:** Zircon 1.2.0 versus vanilla Minecraft 26.3
- **Minecraft build:** 26.3, Mojang mappings, unobfuscated
- **JMH:** 1.37
- **JDK:** Oracle JDK 25.0.5.1+4-LTS-20
- **JVM:** Java HotSpot 64-Bit Server VM
- **VM version:** JDK 25.0.5.1
- **Benchmark mode:** `AverageTime`
- **Time unit:** nanoseconds
- **Forks:** 3
- **Warmup:** 3 iterations, 1 second each
- **Measurement:** 5 iterations, 1 second each
- **GC profiling:** JMH `-prof gc`
- **Gradle:** Gradle daemon and all JMH forked JVMs used JDK 25
- **Machine-readable output:** `jmh-result.text`
- **Raw JMH output:** `jmh-raw-output.txt`
- **CPU model:** Not recorded in the benchmark summary or raw benchmark environment details

## Compatibility

- **Minecraft:** 26.3 or newer (`>=26.3`)
- **Fabric Loader:** 0.20.1 or newer (`>=0.20.1`)
- **Java:** Java 25 or newer (`>=25`)
- **License:** GPL-3.0-or-later

This is the configuration for the release jar labeled for Minecraft 26.3. Zircon uses unobfuscated Minecraft 26.3 sources and Fabric Loom 1.19.7.

## Installation

1. Install a compatible Fabric Loader for Minecraft 26.3 or a later compatible Minecraft release.
2. Run Minecraft once with Java 25 or a later compatible Java release.
3. Download the Zircon jar for Minecraft 26.3.
4. Place the Zircon jar in the Minecraft `mods` folder.
5. Start the game with the matching Fabric profile.

## License

Zircon is licensed under **GPL-3.0-or-later**. The full license is included in `LICENSE`.
