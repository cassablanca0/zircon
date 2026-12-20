package net.zircon.core;

import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.EncoderException;

import java.util.BitSet;

/**
 * Allocation-free packet buffer helpers for {@link BitSet} and {@code long[]} serialization.
 */
public final class PacketByteBufCodecUtil {
	private PacketByteBufCodecUtil() {
	}

	public static void writeBitSet(ByteBuf buf, BitSet bitSet) {
		int bitLength = bitSet.length();
		if (bitLength == 0) {
			buf.writeByte(0);
			return;
		}

		int wordCount = (bitLength + 63) >>> 6;
		writeVarInt(buf, wordCount);
		buf.ensureWritable(wordCount << 3);

		int idx = buf.writerIndex();
		int currentWord = 0;
		long word = 0L;
		for (int bit = bitSet.nextSetBit(0); bit >= 0; bit = (bit == Integer.MAX_VALUE) ? -1 : bitSet.nextSetBit(bit + 1)) {
			int wordIndex = bit >>> 6;
			while (currentWord < wordIndex) {
				buf.setLong(idx, word);
				idx += 8;
				word = 0L;
				currentWord++;
			}
			word |= 1L << bit;
		}
		buf.setLong(idx, word);
		buf.writerIndex(idx + 8);
	}

	public static void writeFixedBitSet(ByteBuf buf, BitSet bitSet, int size) {
		int bitLength = bitSet.length();
		if (bitLength > size) {
			throw new EncoderException("BitSet is larger than expected size (" + bitLength + ">" + size + ")");
		}
		int byteCount = (size + 7) >>> 3;
		if (byteCount == 0) {
			return;
		}
		buf.ensureWritable(byteCount);

		int idx = buf.writerIndex();
		int endIdx = idx + byteCount;

		if (bitLength == 0) {
			int fullWords = byteCount >>> 3;
			for (int i = 0; i < fullWords; i++) {
				buf.setLongLE(idx, 0L);
				idx += 8;
			}
			if (idx < endIdx) {
				writeRemainingBytesLE(buf, idx, 0L, endIdx - idx);
			}
			buf.writerIndex(endIdx);
			return;
		}

		if (byteCount <= 8) {
			long word = firstWord(bitSet);
			writeRemainingBytesLE(buf, idx, word, byteCount);
			buf.writerIndex(endIdx);
			return;
		}

		int fullWords = byteCount >>> 3;
		int currentWord = 0;
		long word = 0L;
		for (int bit = bitSet.nextSetBit(0); bit >= 0; bit = (bit == Integer.MAX_VALUE) ? -1 : bitSet.nextSetBit(bit + 1)) {
			int wordIndex = bit >>> 6;
			while (currentWord < wordIndex) {
				buf.setLongLE(idx, word);
				idx += 8;
				word = 0L;
				currentWord++;
			}
			word |= 1L << bit;
		}
		while (currentWord < fullWords) {
			buf.setLongLE(idx, word);
			idx += 8;
			word = 0L;
			currentWord++;
		}
		if (idx < endIdx) {
			writeRemainingBytesLE(buf, idx, word, endIdx - idx);
		}
		buf.writerIndex(endIdx);
	}

	private static void writeRemainingBytesLE(ByteBuf buf, int idx, long word, int count) {
		switch (count) {
			case 1 -> buf.setByte(idx, (int) word);
			case 2 -> buf.setShortLE(idx, (int) word);
			case 3 -> buf.setMediumLE(idx, (int) word);
			case 4 -> buf.setIntLE(idx, (int) word);
			case 5 -> {
				buf.setIntLE(idx, (int) word);
				buf.setByte(idx + 4, (int) (word >>> 32));
			}
			case 6 -> {
				buf.setIntLE(idx, (int) word);
				buf.setShortLE(idx + 4, (int) (word >>> 32));
			}
			case 7 -> {
				buf.setIntLE(idx, (int) word);
				buf.setMediumLE(idx + 4, (int) (word >>> 32));
			}
			case 8 -> buf.setLongLE(idx, word);
			default -> throw new AssertionError(count);
		}
	}

	private static long firstWord(BitSet bitSet) {
		long word = 0L;
		for (int bit = bitSet.nextSetBit(0); bit >= 0; bit = bitSet.nextSetBit(bit + 1)) {
			word |= 1L << bit;
		}
		return word;
	}

	public static BitSet readSmallFixedBitSet(ByteBuf buf, int size) {
		int byteCount = (size + 7) >>> 3;
		if (byteCount == 0) {
			return new BitSet(0);
		}

		long word = switch (byteCount) {
			case 1 -> buf.readUnsignedByte();
			case 2 -> buf.readUnsignedShortLE();
			case 3 -> buf.readUnsignedMediumLE();
			case 4 -> buf.readUnsignedIntLE();
			case 5 -> buf.readUnsignedIntLE() | ((long) buf.readUnsignedByte() << 32);
			case 6 -> buf.readUnsignedIntLE() | ((long) buf.readUnsignedShortLE() << 32);
			case 7 -> buf.readUnsignedIntLE() | ((long) buf.readUnsignedMediumLE() << 32);
			case 8 -> buf.readLongLE();
			default -> throw new AssertionError(byteCount);
		};

		if (word == 0L) {
			return new BitSet(0);
		}
		BitSet bitSet = new BitSet(64 - Long.numberOfLeadingZeros(word));
		while (word != 0L) {
			int bit = Long.numberOfTrailingZeros(word);
			bitSet.set(bit);
			word &= word - 1L;
		}
		return bitSet;
	}

	public static void writeLongArray(ByteBuf buf, long[] array) {
		int len = array.length;
		writeVarInt(buf, len);
		if (len == 0) {
			return;
		}
		buf.ensureWritable(len << 3);
		int idx = buf.writerIndex();
		for (int i = 0; i < len; i++) {
			buf.setLong(idx, array[i]);
			idx += 8;
		}
		buf.writerIndex(idx);
	}

	public static void writeFixedSizeLongArray(ByteBuf buf, long[] array) {
		int len = array.length;
		if (len == 0) {
			return;
		}
		buf.ensureWritable(len << 3);
		int idx = buf.writerIndex();
		for (int i = 0; i < len; i++) {
			buf.setLong(idx, array[i]);
			idx += 8;
		}
		buf.writerIndex(idx);
	}

	private static void writeVarInt(ByteBuf buf, int value) {
		if ((value & ~0x7F) == 0) {
			buf.writeByte(value);
			return;
		}
		while ((value & ~0x7F) != 0) {
			buf.writeByte((value & 0x7F) | 0x80);
			value >>>= 7;
		}
		buf.writeByte(value);
	}
}
