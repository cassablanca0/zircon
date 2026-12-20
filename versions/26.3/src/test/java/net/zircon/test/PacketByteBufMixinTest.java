package net.zircon.test;

import io.netty.buffer.Unpooled;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.spongepowered.asm.mixin.MixinEnvironment;

import java.util.BitSet;

import static org.junit.jupiter.api.Assertions.*;

final class PacketByteBufMixinTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void mixinEnvironmentAuditsCleanlyAndZirconIsLoaded() {
		assertTrue(FabricLoader.getInstance().isModLoaded("zircon"));
		MixinEnvironment.getCurrentEnvironment().audit();
	}

	@Test
	void nbtRoundTripThroughFriendlyByteBuf() {
		CompoundTag root = new CompoundTag();
		root.putString("ascii_key", "minecraft:overworld");
		root.putString("empty_key", "");
		root.putString("unicode_key", "café-日本語-\uD83D\uDE80");
		root.putInt("int_val", 123456);
		root.putByteArray("bytes", new byte[]{0, 1, -1, 127, -128});
		root.putIntArray("ints", new int[]{0, Integer.MIN_VALUE, Integer.MAX_VALUE});
		root.putLongArray("heightmap", new long[]{1L, -1L, 0x0123456789ABCDEFL});

		CompoundTag nested = new CompoundTag();
		nested.putBoolean("flag", true);
		ListTag list = new ListTag();
		list.add(StringTag.valueOf("entry-1"));
		list.add(StringTag.valueOf("entry-\0-null"));
		nested.put("items", list);
		root.put("nested", nested);

		for (boolean direct : new boolean[]{false, true}) {
			FriendlyByteBuf buf = new FriendlyByteBuf(direct ? Unpooled.directBuffer() : Unpooled.buffer());
			try {
				buf.writeNbt(root);
				buf.writeNbt((Tag) null);

				CompoundTag readRoot = buf.readNbt();
				Tag readNull = buf.readNbt(NbtAccounter.unlimitedHeap());

				assertEquals(root, readRoot, "direct=" + direct);
				assertNull(readNull, "direct=" + direct);
				assertEquals(0, buf.readableBytes(), "direct=" + direct);
			} finally {
				buf.release();
			}
		}
	}

	@Test
	void bitSetAndLongArrayRoundTripThroughFriendlyByteBuf() {
		BitSet dynamic = new BitSet();
		dynamic.set(0);
		dynamic.set(65);
		dynamic.set(129);

		BitSet fixedSmall = new BitSet();
		fixedSmall.set(3);
		fixedSmall.set(18);
		fixedSmall.set(22);

		BitSet fixedLarge = new BitSet();
		fixedLarge.set(0);
		fixedLarge.set(63);
		fixedLarge.set(64);
		fixedLarge.set(99);

		long[] longs = {10L, 20L, -30L};
		long[] emptyLongs = {};

		for (boolean direct : new boolean[]{false, true}) {
			FriendlyByteBuf buf = new FriendlyByteBuf(direct ? Unpooled.directBuffer() : Unpooled.buffer());
			try {
				buf.writeBitSet(dynamic);
				buf.writeBitSet(new BitSet());
				buf.writeFixedBitSet(fixedSmall, 24);
				buf.writeFixedBitSet(fixedLarge, 100);
				buf.writeLongArray(longs);
				buf.writeLongArray(emptyLongs);
				FriendlyByteBuf.writeFixedSizeLongArray(buf, longs);

				assertEquals(dynamic, buf.readBitSet(), "direct=" + direct);
				assertEquals(new BitSet(), buf.readBitSet(), "direct=" + direct);
				assertEquals(fixedSmall, buf.readFixedBitSet(24), "direct=" + direct);
				assertEquals(fixedLarge, buf.readFixedBitSet(100), "direct=" + direct);
				assertArrayEquals(longs, buf.readLongArray(), "direct=" + direct);
				assertArrayEquals(emptyLongs, buf.readLongArray(), "direct=" + direct);
				assertArrayEquals(longs, FriendlyByteBuf.readFixedSizeLongArray(buf, new long[longs.length]), "direct=" + direct);
				assertEquals(0, buf.readableBytes(), "direct=" + direct);
			} finally {
				buf.release();
			}
		}
	}
}
