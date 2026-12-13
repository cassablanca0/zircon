package net.zircon.bench;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufInputStream;
import io.netty.buffer.ByteBufOutputStream;
import io.netty.buffer.Unpooled;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtSizeTracker;
import net.minecraft.nbt.NbtString;
import net.zircon.core.DirectByteBufDataInput;
import net.zircon.core.DirectByteBufDataOutput;
import net.zircon.core.PacketByteBufCodecUtil;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.BitSet;
import java.util.concurrent.TimeUnit;

@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 3, time = 1, timeUnit = TimeUnit.SECONDS)
@Measurement(iterations = 5, time = 1, timeUnit = TimeUnit.SECONDS)
@Fork(1)
@State(Scope.Thread)
public class ZirconBenchmark {
	private NbtCompound sampleNbt;
	private ByteBuf writeBuf;
	private ByteBuf readNbtBuf;
	private BitSet dynamicBitSet;
	private BitSet fixedBitSet;

	private DirectByteBufDataOutput directOut;
	private DirectByteBufDataInput directIn;

	@Setup(Level.Trial)
	public void setup() throws IOException {
		sampleNbt = new NbtCompound();
		sampleNbt.putString("id", "minecraft:chest");
		sampleNbt.putInt("x", 128);
		sampleNbt.putInt("y", 64);
		sampleNbt.putInt("z", -256);
		sampleNbt.putLongArray("MOTION_BLOCKING", new long[37]);
		NbtList items = new NbtList();
		for (int i = 0; i < 6; i++) {
			NbtCompound item = new NbtCompound();
			item.putByte("Slot", (byte) i);
			item.putString("id", "minecraft:diamond_pickaxe");
			item.putInt("count", 1);
			items.add(item);
		}
		sampleNbt.put("Items", items);

		writeBuf = Unpooled.buffer(4096);
		readNbtBuf = Unpooled.buffer(4096);
		NbtIo.writeForPacket(sampleNbt, new ByteBufOutputStream(readNbtBuf));

		dynamicBitSet = new BitSet(128);
		dynamicBitSet.set(0);
		dynamicBitSet.set(17);
		dynamicBitSet.set(65);
		dynamicBitSet.set(120);

		fixedBitSet = new BitSet(24);
		fixedBitSet.set(1);
		fixedBitSet.set(9);
		fixedBitSet.set(21);

		directOut = new DirectByteBufDataOutput();
		directIn = new DirectByteBufDataInput();
	}

	@TearDown(Level.Trial)
	public void tearDown() {
		writeBuf.release();
		readNbtBuf.release();
	}

	@Benchmark
	public int vanillaWriteNbt() throws IOException {
		writeBuf.clear();
		NbtIo.writeForPacket(sampleNbt, new ByteBufOutputStream(writeBuf));
		return writeBuf.writerIndex();
	}

	@Benchmark
	public int zirconWriteNbt() throws IOException {
		writeBuf.clear();
		directOut.reset(writeBuf);
		NbtIo.writeForPacket(sampleNbt, directOut);
		directOut.reset(null);
		return writeBuf.writerIndex();
	}

	@Benchmark
	public NbtElement vanillaReadNbt() throws IOException {
		readNbtBuf.readerIndex(0);
		return NbtIo.read(new ByteBufInputStream(readNbtBuf), NbtSizeTracker.ofUnlimitedBytes());
	}

	@Benchmark
	public NbtElement zirconReadNbt() throws IOException {
		readNbtBuf.readerIndex(0);
		directIn.reset(readNbtBuf);
		NbtElement nbt = NbtIo.read(directIn, NbtSizeTracker.ofUnlimitedBytes());
		directIn.reset(null);
		return nbt;
	}

	@Benchmark
	public int vanillaWriteBitSet() {
		writeBuf.clear();
		PacketByteBufCodecUtil.writeLongArray(writeBuf, dynamicBitSet.toLongArray());
		return writeBuf.writerIndex();
	}

	@Benchmark
	public int zirconWriteBitSet() {
		writeBuf.clear();
		PacketByteBufCodecUtil.writeBitSet(writeBuf, dynamicBitSet);
		return writeBuf.writerIndex();
	}

	@Benchmark
	public int vanillaWriteFixedBitSet() {
		writeBuf.clear();
		writeBuf.writeBytes(Arrays.copyOf(fixedBitSet.toByteArray(), 3));
		return writeBuf.writerIndex();
	}

	@Benchmark
	public int zirconWriteFixedBitSet() {
		writeBuf.clear();
		PacketByteBufCodecUtil.writeFixedBitSet(writeBuf, fixedBitSet, 24);
		return writeBuf.writerIndex();
	}
}
