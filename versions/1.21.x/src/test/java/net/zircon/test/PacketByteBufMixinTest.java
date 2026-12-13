package net.zircon.test;

import io.netty.buffer.Unpooled;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtSizeTracker;
import net.minecraft.nbt.NbtString;
import net.minecraft.network.PacketByteBuf;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.spongepowered.asm.mixin.MixinEnvironment;

import java.util.BitSet;

import static org.junit.jupiter.api.Assertions.*;

final class PacketByteBufMixinTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.createGameVersion();
		Bootstrap.initialize();
	}

	@Test
	void mixinEnvironmentAuditsCleanlyAndZirconIsLoaded() {
		assertTrue(FabricLoader.getInstance().isModLoaded("zircon"));
		MixinEnvironment.getCurrentEnvironment().audit();
	}

	@Test
	void nbtRoundTripThroughPacketByteBuf() {
		NbtCompound root = new NbtCompound();
		root.putString("ascii_key", "minecraft:overworld");
		root.putString("unicode_key", "café-日本語-\uD83D\uDE80");
		root.putInt("int_val", 123456);
		root.putLongArray("heightmap", new long[]{1L, -1L, 0x0123456789ABCDEFL});

		NbtCompound nested = new NbtCompound();
		nested.putBoolean("flag", true);
		NbtList list = new NbtList();
		list.add(NbtString.of("entry-1"));
		list.add(NbtString.of("entry-\0-null"));
		nested.put("items", list);
		root.put("nested", nested);

		PacketByteBuf buf = new PacketByteBuf(Unpooled.buffer());
		try {
			buf.writeNbt(root);
			buf.writeNbt((NbtElement) null);

			NbtCompound readRoot = buf.readNbt();
			NbtElement readNull = buf.readNbt(NbtSizeTracker.ofUnlimitedBytes());

			assertEquals(root, readRoot);
			assertNull(readNull);
			assertEquals(0, buf.readableBytes());
		} finally {
			buf.release();
		}
	}

	@Test
	void bitSetAndLongArrayRoundTripThroughPacketByteBuf() {
		BitSet dynamic = new BitSet();
		dynamic.set(0);
		dynamic.set(65);
		dynamic.set(129);

		BitSet fixed = new BitSet();
		fixed.set(3);
		fixed.set(18);
		fixed.set(22);

		long[] longs = {10L, 20L, -30L};

		PacketByteBuf buf = new PacketByteBuf(Unpooled.buffer());
		try {
			buf.writeBitSet(dynamic);
			buf.writeBitSet(fixed, 24);
			buf.writeLongArray(longs);

			assertEquals(dynamic, buf.readBitSet());
			assertEquals(fixed, buf.readBitSet(24));
			assertArrayEquals(longs, buf.readLongArray());
			assertEquals(0, buf.readableBytes());
		} finally {
			buf.release();
		}
	}
}
