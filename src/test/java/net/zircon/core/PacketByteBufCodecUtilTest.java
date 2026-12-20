package net.zircon.core;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.EncoderException;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.BitSet;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

final class PacketByteBufCodecUtilTest {
	@Test
	void writeBitSetMatchesToLongArray() {
		BitSet empty = new BitSet();
		BitSet singleWord = new BitSet();
		singleWord.set(0);
		singleWord.set(17);
		singleWord.set(63);

		BitSet multiWord = new BitSet();
		multiWord.set(2);
		multiWord.set(130);
		multiWord.set(255);

		for (BitSet bs : new BitSet[]{empty, singleWord, multiWord}) {
			ByteBuf expected = Unpooled.buffer();
			ByteBuf actual = Unpooled.buffer();
			try {
				long[] words = bs.toLongArray();
				PacketByteBufCodecUtil.writeLongArray(expected, words);
				PacketByteBufCodecUtil.writeBitSet(actual, bs);
				assertEquals(expected, actual);
			} finally {
				expected.release();
				actual.release();
			}
		}
	}

	@Test
	void fixedBitSetWriteAndReadMatchVanillaByteArray() {
		int[] sizes = {0, 1, 7, 8, 20, 32, 40, 48, 56, 64, 100};
		for (int size : sizes) {
			BitSet bs = new BitSet();
			if (size > 0) {
				bs.set(0);
				if (size > 5) bs.set(5);
				if (size > 19) bs.set(19);
				bs.set(size - 1);
			}

			ByteBuf expected = Unpooled.buffer();
			ByteBuf actual = Unpooled.buffer();
			try {
				int byteCount = (size + 7) >>> 3;
				expected.writeBytes(Arrays.copyOf(bs.toByteArray(), byteCount));
				PacketByteBufCodecUtil.writeFixedBitSet(actual, bs, size);
				assertEquals(expected, actual);

				if (size <= 64) {
					BitSet decoded = PacketByteBufCodecUtil.readSmallFixedBitSet(actual, size);
					assertEquals(bs, decoded);
					assertEquals(0, actual.readableBytes());
				}
			} finally {
				expected.release();
				actual.release();
			}
		}

		BitSet tooBig = new BitSet();
		tooBig.set(20);
		ByteBuf buf = Unpooled.buffer();
		try {
			assertThrows(EncoderException.class, () -> PacketByteBufCodecUtil.writeFixedBitSet(buf, tooBig, 20));
		} finally {
			buf.release();
		}
	}

	@Test
	void fixedBitSetWritesMatchVanillaAcrossSizesAndPatterns() {
		Random random = new Random(0x5EED);
		for (int size = 0; size <= 192; size++) {
			for (int sample = 0; sample < 8; sample++) {
				BitSet bitSet = new BitSet(size);
				for (int bit = 0; bit < size; bit++) {
					if (random.nextBoolean()) {
						bitSet.set(bit);
					}
				}

				ByteBuf expected = Unpooled.buffer();
				ByteBuf actual = Unpooled.buffer();
				try {
					int byteCount = (size + 7) >>> 3;
					expected.writeBytes(Arrays.copyOf(bitSet.toByteArray(), byteCount));
					PacketByteBufCodecUtil.writeFixedBitSet(actual, bitSet, size);
					assertEquals(expected, actual, "size=" + size + ", sample=" + sample);
					if (size <= 64) {
						assertEquals(bitSet, PacketByteBufCodecUtil.readSmallFixedBitSet(actual, size), "size=" + size + ", sample=" + sample);
						assertEquals(0, actual.readableBytes(), "size=" + size + ", sample=" + sample);
					}
				} finally {
					expected.release();
					actual.release();
				}
			}
		}
	}
}
