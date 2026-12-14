package net.zircon.core;

import io.netty.buffer.ByteBuf;

import java.io.DataInput;
import java.io.EOFException;
import java.io.IOException;
import java.io.UTFDataFormatException;
import java.nio.charset.StandardCharsets;

/**
 * Reusable {@link DataInput} reading directly from a Netty {@link ByteBuf}
 * without stream wrappers or per-string {@code byte[]}/{@code char[]} allocations on ASCII keys.
 */
public final class DirectByteBufDataInput implements DataInput {
	private ByteBuf buf;

	public ByteBuf swap(ByteBuf next) {
		ByteBuf previous = this.buf;
		this.buf = next;
		return previous;
	}

	public void reset(ByteBuf buf) {
		this.buf = buf;
	}

	private void checkReadable(int bytes) throws EOFException {
		if (buf.readableBytes() < bytes) {
			throw new EOFException();
		}
	}

	@Override
	public void readFully(byte[] b) throws IOException {
		readFully(b, 0, b.length);
	}

	@Override
	public void readFully(byte[] b, int off, int len) throws IOException {
		checkReadable(len);
		buf.readBytes(b, off, len);
	}

	@Override
	public int skipBytes(int n) {
		if (n <= 0) {
			return 0;
		}
		int skipped = Math.min(buf.readableBytes(), n);
		buf.skipBytes(skipped);
		return skipped;
	}

	@Override
	public boolean readBoolean() throws IOException {
		checkReadable(1);
		return buf.readBoolean();
	}

	@Override
	public byte readByte() throws IOException {
		checkReadable(1);
		return buf.readByte();
	}

	@Override
	public int readUnsignedByte() throws IOException {
		checkReadable(1);
		return buf.readUnsignedByte();
	}

	@Override
	public short readShort() throws IOException {
		checkReadable(2);
		return buf.readShort();
	}

	@Override
	public int readUnsignedShort() throws IOException {
		checkReadable(2);
		return buf.readUnsignedShort();
	}

	@Override
	public char readChar() throws IOException {
		checkReadable(2);
		return buf.readChar();
	}

	@Override
	public int readInt() throws IOException {
		checkReadable(4);
		return buf.readInt();
	}

	@Override
	public long readLong() throws IOException {
		checkReadable(8);
		return buf.readLong();
	}

	@Override
	public float readFloat() throws IOException {
		checkReadable(4);
		return buf.readFloat();
	}

	@Override
	public double readDouble() throws IOException {
		checkReadable(8);
		return buf.readDouble();
	}

	@Override
	public String readLine() throws IOException {
		if (buf.readableBytes() == 0) {
			return null;
		}
		StringBuilder sb = new StringBuilder();
		while (buf.isReadable()) {
			int c = buf.readUnsignedByte();
			if (c == '\n') {
				break;
			}
			if (c == '\r') {
				if (buf.isReadable() && buf.getUnsignedByte(buf.readerIndex()) == '\n') {
					buf.skipBytes(1);
				}
				break;
			}
			sb.append((char) c);
		}
		return sb.toString();
	}

	@Override
	public String readUTF() throws IOException {
		int utflen = readUnsignedShort();
		if (utflen == 0) {
			return "";
		}
		checkReadable(utflen);

		int start = buf.readerIndex();
		int limit = start + utflen;
		boolean ascii;

		if (utflen >= 8) {
			int pos = start;
			ascii = true;
			while (pos + 8 <= limit) {
				if ((buf.getLong(pos) & 0x8080808080808080L) != 0L) {
					ascii = false;
					break;
				}
				pos += 8;
			}
			if (ascii && pos < limit) {
				long mask = (1L << ((limit - pos) << 3)) - 1L;
				ascii = (buf.getLong(limit - 8) & mask & 0x8080808080808080L) == 0L;
			}
		} else if (start + 8 <= buf.writerIndex()) {
			long mask = -1L << ((8 - utflen) << 3);
			ascii = (buf.getLong(start) & mask & 0x8080808080808080L) == 0L;
		} else {
			ascii = true;
			for (int i = start; i < limit; i++) {
				if ((buf.getByte(i) & 0x80) != 0) {
					ascii = false;
					break;
				}
			}
		}

		if (ascii) {
			String result = buf.toString(start, utflen, StandardCharsets.US_ASCII);
			buf.readerIndex(limit);
			return result;
		}

		return readModifiedUtf8(start, utflen);
	}

	private String readModifiedUtf8(int start, int utflen) throws UTFDataFormatException {
		char[] chars = new char[utflen];
		int charCount = 0;
		int pos = start;
		int end = start + utflen;

		while (pos < end) {
			int c = buf.getByte(pos) & 0xFF;
			if (c < 128) {
				pos++;
				chars[charCount++] = (char) c;
			} else if ((c >> 5) == 0b110) {
				if (pos + 1 >= end) {
					throw new UTFDataFormatException("malformed input: partial character at end");
				}
				int c2 = buf.getByte(pos + 1) & 0xFF;
				if ((c2 & 0xC0) != 0x80) {
					throw new UTFDataFormatException("malformed input around byte " + (pos - start + 1));
				}
				pos += 2;
				chars[charCount++] = (char) (((c & 0x1F) << 6) | (c2 & 0x3F));
			} else if ((c >> 4) == 0b1110) {
				if (pos + 2 >= end) {
					throw new UTFDataFormatException("malformed input: partial character at end");
				}
				int c2 = buf.getByte(pos + 1) & 0xFF;
				int c3 = buf.getByte(pos + 2) & 0xFF;
				if ((c2 & 0xC0) != 0x80 || (c3 & 0xC0) != 0x80) {
					throw new UTFDataFormatException("malformed input around byte " + (pos - start + 2));
				}
				pos += 3;
				chars[charCount++] = (char) (((c & 0x0F) << 12) | ((c2 & 0x3F) << 6) | (c3 & 0x3F));
			} else {
				throw new UTFDataFormatException("malformed input around byte " + (pos - start));
			}
		}

		buf.readerIndex(end);
		return new String(chars, 0, charCount);
	}
}
