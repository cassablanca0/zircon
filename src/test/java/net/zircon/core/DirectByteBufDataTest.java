package net.zircon.core;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufInputStream;
import io.netty.buffer.ByteBufOutputStream;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.UTFDataFormatException;

import static org.junit.jupiter.api.Assertions.*;

final class DirectByteBufDataTest {
	@Test
	void utfAndPrimitivesMatchJdkStreams() throws IOException {
		String[] samples = {
			"",
			"a",
			"MOTION_BLOCKING",
			"minecraft:overworld",
			"a".repeat(32),
			"a".repeat(128),
			"null\0byte",
			"café-naïve-résumé",
			"日本語テスト",
			"emoji-\uD83D\uDE80-test",
			"\u20AC".repeat(400)
		};

		for (boolean direct : new boolean[]{false, true}) {
			ByteBuf expectedBuf = direct ? Unpooled.directBuffer() : Unpooled.buffer();
			ByteBuf actualBuf = direct ? Unpooled.directBuffer() : Unpooled.buffer();
			try {
				try (DataOutputStream jdkOut = new DataOutputStream(new ByteBufOutputStream(expectedBuf))) {
					writeSamplePayload(jdkOut, samples);
				}

				DirectByteBufDataOutput directOut = new DirectByteBufDataOutput();
				directOut.reset(actualBuf);
				writeSamplePayload(directOut, samples);
				directOut.reset(null);

				assertEquals(expectedBuf, actualBuf, "direct=" + direct);

				try (DataInputStream jdkIn = new DataInputStream(new ByteBufInputStream(expectedBuf.duplicate()))) {
					DirectByteBufDataInput directIn = new DirectByteBufDataInput();
					directIn.reset(actualBuf);
					assertSamplePayloadMatches(jdkIn, directIn, samples.length);
					assertEquals(0, actualBuf.readableBytes(), "direct=" + direct);
					directIn.reset(null);
				}
			} finally {
				expectedBuf.release();
				actualBuf.release();
			}
		}
	}

	@Test
	void rejectsTooLongUtfAndMalformedUtfAndEof() {
		ByteBuf buf = Unpooled.buffer();
		try {
			DirectByteBufDataOutput out = new DirectByteBufDataOutput();
			out.reset(buf);
			String oversized = "a".repeat(65536);
			assertThrows(UTFDataFormatException.class, () -> out.writeUTF(oversized));

			DirectByteBufDataInput in = new DirectByteBufDataInput();
			in.reset(buf);
			assertEquals(0, in.skipBytes(-5));
			assertThrows(EOFException.class, in::readByte);

			// Invalid 4-byte UTF-8 sequence (0xF0 ...) is invalid in Modified UTF-8
			buf.writeShort(4);
			buf.writeBytes(new byte[]{(byte) 0xF0, (byte) 0x9F, (byte) 0x9A, (byte) 0x80});
			assertThrows(UTFDataFormatException.class, in::readUTF);

			// Truncated 2-byte sequence
			buf.clear();
			buf.writeShort(1);
			buf.writeByte(0xC2);
			assertThrows(UTFDataFormatException.class, in::readUTF);

			// Bad continuation byte in 2-byte sequence
			buf.clear();
			buf.writeShort(2);
			buf.writeBytes(new byte[]{(byte) 0xC2, 0x41});
			assertThrows(UTFDataFormatException.class, in::readUTF);

			// Truncated 3-byte sequence
			buf.clear();
			buf.writeShort(2);
			buf.writeBytes(new byte[]{(byte) 0xE2, (byte) 0x82});
			assertThrows(UTFDataFormatException.class, in::readUTF);

			// Bad continuation byte in 3-byte sequence
			buf.clear();
			buf.writeShort(3);
			buf.writeBytes(new byte[]{(byte) 0xE2, (byte) 0x82, 0x41});
			assertThrows(UTFDataFormatException.class, in::readUTF);
		} finally {
			buf.release();
		}
	}

	@Test
	void maximumLengthUtfMatchesJdkStreams() throws IOException {
		String[] samples = {
			"a".repeat(65535),
			"\u20AC".repeat(21845)
		};

		for (String sample : samples) {
			ByteBuf expected = Unpooled.buffer();
			ByteBuf actual = Unpooled.buffer();
			try {
				try (DataOutputStream jdkOut = new DataOutputStream(new ByteBufOutputStream(expected))) {
					jdkOut.writeUTF(sample);
				}
				DirectByteBufDataOutput directOut = new DirectByteBufDataOutput();
				directOut.reset(actual);
				directOut.writeUTF(sample);
				directOut.reset(null);

				assertEquals(expected, actual);

				DirectByteBufDataInput directIn = new DirectByteBufDataInput();
				directIn.reset(actual);
				assertEquals(sample, directIn.readUTF());
				assertEquals(0, actual.readableBytes());
				directIn.reset(null);
			} finally {
				expected.release();
				actual.release();
			}
		}
	}

	@Test
	void supportsReentrantSwap() throws IOException {
		ByteBuf outer = Unpooled.buffer();
		ByteBuf inner = Unpooled.buffer();
		try {
			DirectByteBufDataOutput out = new DirectByteBufDataOutput();
			ByteBuf prev1 = out.swap(outer);
			assertNull(prev1);
			out.writeUTF("outer-1");

			ByteBuf prev2 = out.swap(inner);
			assertSame(outer, prev2);
			out.writeUTF("inner");
			out.reset(prev2);

			out.writeUTF("outer-2");
			out.reset(prev1);

			DirectByteBufDataInput in = new DirectByteBufDataInput();
			ByteBuf inPrev1 = in.swap(outer);
			assertEquals("outer-1", in.readUTF());
			ByteBuf inPrev2 = in.swap(inner);
			assertEquals("inner", in.readUTF());
			in.reset(inPrev2);
			assertEquals("outer-2", in.readUTF());
			in.reset(inPrev1);
		} finally {
			outer.release();
			inner.release();
		}
	}

	private static void writeSamplePayload(java.io.DataOutput out, String[] strings) throws IOException {
		out.writeBoolean(true);
		out.writeByte(-42);
		out.writeShort(12345);
		out.writeChar('Z');
		out.writeInt(0x12345678);
		out.writeLong(0x1122334455667788L);
		out.writeFloat(3.5f);
		out.writeDouble(-99.25);
		out.writeBytes("ABC");
		out.writeChars("XY");
		out.write(new byte[]{1, 2, 3, 4}, 1, 2);
		for (String s : strings) {
			out.writeUTF(s);
		}
	}

	private static void assertSamplePayloadMatches(java.io.DataInput expected, java.io.DataInput actual, int stringCount) throws IOException {
		assertEquals(expected.readBoolean(), actual.readBoolean());
		assertEquals(expected.readByte(), actual.readByte());
		assertEquals(expected.readShort(), actual.readShort());
		assertEquals(expected.readChar(), actual.readChar());
		assertEquals(expected.readInt(), actual.readInt());
		assertEquals(expected.readLong(), actual.readLong());
		assertEquals(expected.readFloat(), actual.readFloat());
		assertEquals(expected.readDouble(), actual.readDouble());

		byte[] expBytes = new byte[3];
		byte[] actBytes = new byte[3];
		expected.readFully(expBytes);
		actual.readFully(actBytes);
		assertArrayEquals(expBytes, actBytes);

		assertEquals(expected.readChar(), actual.readChar());
		assertEquals(expected.readChar(), actual.readChar());
		assertEquals(expected.readByte(), actual.readByte());
		assertEquals(expected.readByte(), actual.readByte());

		for (int i = 0; i < stringCount; i++) {
			assertEquals(expected.readUTF(), actual.readUTF());
		}
	}
}
