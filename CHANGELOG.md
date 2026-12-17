# Changelog

## 1.1.0 - 2026-12-15

### Stable release
- Released 1.1.0 after validating the protocol codecs on Minecraft 1.21.x and 26.2.
- Added fixed `BitSet` serialization equivalence coverage across sizes 0–128 and randomized bit patterns.
- Removed reliance on `sun.misc.Unsafe` and private `BitSet` internals; direct serialization now uses supported public APIs, avoiding JDK deprecation/removal warnings.
- Built and verified the Minecraft 1.21.x and 26.2 artifacts.

### Performance
- See [`benchmarkssss.txt`](benchmarkssss.txt) for JMH results from the final stable implementation, including measurement uncertainty and tradeoffs.

## 1.1.0-beta.1 - 2026-12-14

### Performance
- Optimized direct Modified UTF-8 writes: encoded length and ASCII status are determined up front, buffer capacity is reserved once, and ASCII strings use Netty's bulk ASCII writer. NBT compounds and lists write many names and string values, so reducing per-byte writes and repeated capacity checks improves the full NBT serialization workload.
- Optimized fixed `BitSet` serialization for payloads up to 64 bits. Zircon packs set bits into a primitive word and writes the result using little-endian primitives; the 24-bit path emits the payload with a single medium write instead of writing individual bytes.
- Added an updated JMH comparison in `benchmarkssss.txt`.

### Compatibility
- The wire format is unchanged.
- The NBT read implementation was not changed in this release. Its updated benchmark result is a remeasurement, not a performance improvement attributed to this release.
