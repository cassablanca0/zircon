package net.zircon.core;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;

import java.io.DataOutput;
import java.io.IOException;
import java.io.UTFDataFormatException;

/**
 * Reusable {@link DataOutput} writing directly to a Netty {@link ByteBuf}
 * without stream wrappers or {@code DataOutputStream.writeUTF} buffer allocations.
 */
public final class DirectByteBufDataOutput implements DataOutput {
	private ByteBuf buf;

	public ByteBuf swap(ByteBuf next) {
		ByteBuf previous = this.buf;
		this.buf = next;
		return previous;
	}

	public void reset(ByteBuf buf) {
		this.buf = buf;
	}

	@Override
	public void write(int b) {
		buf.writeByte(b);
	}

	@Override
	public void write(byte[] b) {
		buf.writeBytes(b);
	}

	@Override
	public void write(byte[] b, int off, int len) {
		buf.writeBytes(b, off, len);
	}

	@Override
	public void writeBoolean(boolean v) {
		buf.writeBoolean(v);
	}

	@Override
	public void writeByte(int v) {
		buf.writeByte(v);
	}

	@Override
	public void writeShort(int v) {
		buf.writeShort(v);
	}

	@Override
	public void writeChar(int v) {
		buf.writeChar(v);
	}

	@Override
	public void writeInt(int v) {
		buf.writeInt(v);
	}

	@Override
	public void writeLong(long v) {
		buf.writeLong(v);
	}

	@Override
	public void writeFloat(float v) {
		buf.writeFloat(v);
	}

	@Override
	public void writeDouble(double v) {
		buf.writeDouble(v);
	}

	@Override
	public void writeBytes(String s) {
		int len = s.length();
		buf.ensureWritable(len);
		for (int i = 0; i < len; i++) {
			buf.writeByte(s.charAt(i));
		}
	}

	@Override
	public void writeChars(String s) {
		int len = s.length();
		buf.ensureWritable(len << 1);
		for (int i = 0; i < len; i++) {
			buf.writeChar(s.charAt(i));
		}
	}

	@Override
	public void writeUTF(String s) throws IOException {
		int strlen = s.length();
		if (strlen <= 21845) {
			int lenPos = buf.writerIndex();
			buf.writeShort(0);
			int start = buf.writerIndex();
			for (int i = 0; i < strlen; i++) {
				char c = s.charAt(i);
				if (c >= 0x0001 && c <= 0x007F) {
					buf.writeByte(c);
				} else if (c > 0x07FF) {
					buf.writeByte(0xE0 | ((c >> 12) & 0x0F));
					buf.writeByte(0x80 | ((c >> 6) & 0x3F));
					buf.writeByte(0x80 | (c & 0x3F));
				} else {
					buf.writeByte(0xC0 | ((c >> 6) & 0x1F));
					buf.writeByte(0x80 | (c & 0x3F));
				}
			}
			buf.setShort(lenPos, buf.writerIndex() - start);
			return;
		}

		int utflen = 0;
		boolean ascii = true;

		for (int i = 0; i < strlen; i++) {
			char c = s.charAt(i);
			if (c >= 0x0001 && c <= 0x007F) {
				utflen++;
			} else {
				ascii = false;
				utflen += (c > 0x07FF) ? 3 : 2;
			}
		}

		if (utflen > 65535) {
			throw new UTFDataFormatException("encoded string too long: " + utflen + " bytes");
		}

		buf.writeShort(utflen);
		if (utflen == 0) {
			return;
		}
		if (ascii) {
			ByteBufUtil.writeAscii(buf, s);
			return;
		}

		buf.ensureWritable(utflen);
		for (int i = 0; i < strlen; i++) {
			char c = s.charAt(i);
			if (c >= 0x0001 && c <= 0x007F) {
				buf.writeByte(c);
			} else if (c > 0x07FF) {
				buf.writeByte(0xE0 | ((c >> 12) & 0x0F));
				buf.writeByte(0x80 | ((c >> 6) & 0x3F));
				buf.writeByte(0x80 | (c & 0x3F));
			} else {
				buf.writeByte(0xC0 | ((c >> 6) & 0x1F));
				buf.writeByte(0x80 | (c & 0x3F));
			}
		}
	}
}
