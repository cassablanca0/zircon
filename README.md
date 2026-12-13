# Zircon

**Your packets could use a little polishing.**

Zircon is a small Minecraft networking optimization mod focused on reducing unnecessary work during packet string encoding.

It currently replaces Minecraft's vanilla string encoder with a custom implementation that writes UTF-8 data directly into Netty's ByteBuf, avoiding an intermediate buffer in the encoding process.

That's pretty much it. For now.

### Features
- Custom UTF-8 packet string encoder
- Direct ByteBuf writing
- Optimized handling of short strings
- Lightweight implementation
- No configuration required

### Compatibility
- Minecraft 1.21.1
- Fabric
- Java 21+

### Notes
Zircon is still in its early stages. Performance improvements have not yet been independently benchmarked, and results may vary depending on the workload.

More optimizations are planned.
Modrinth Page: Coming Soon...
