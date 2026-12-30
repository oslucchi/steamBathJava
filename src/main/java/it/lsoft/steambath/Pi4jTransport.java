package it.lsoft.steambath;

import java.io.IOException;
import java.util.Arrays;

import com.pi4j.Pi4J;
import com.pi4j.context.Context;
import com.pi4j.io.i2c.I2C;
import com.pi4j.io.i2c.I2CImplementation;

/**
 * Talks to one device on /dev/i2c-1. The device is opened on first use and
 * reopened after an error, so the application can start without the Arduino.
 */
public class Pi4jTransport implements I2CTransport
{
	private static final int BUS = 1;

	private final int address;
	private Context pi4j;
	private I2C device;

	public Pi4jTransport(int address)
	{
		this.address = address;
	}

	private I2C open()
	{
		if (pi4j == null)
		{
			pi4j = Pi4J.newAutoContext();
		}
		if (device == null)
		{
			// DIRECT = plain I2C messages, the same bytes on the wire as Pi4J 1.x.
			// SMBUS would change the framing seen by the Arduino, and FILE cannot
			// write at all: Pi4J 4.0.2 opens the device read-only.
			device = pi4j.create(I2C.newConfigBuilder(pi4j)
					.id("arduino-" + address)
					.bus(BUS)
					.device(address)
					.i2cImplementation(I2CImplementation.DIRECT)
					.build());
		}
		return device;
	}

	private IOException failed(String action, RuntimeException e)
	{
		if (pi4j != null)
		{
			try
			{
				pi4j.shutdown();
			}
			catch (RuntimeException ignored)
			{
				// the original error is the one worth reporting
			}
		}
		pi4j = null;
		device = null;
		return new IOException("I2C " + action + " failed on device " + address + ": " + e.getMessage(), e);
	}

	@Override
	public void write(byte[] buffer, int offset, int length) throws IOException
	{
		try
		{
			// Do not rely on Pi4J honouring offset and length (FILE mode ignores
			// them): hand it an array holding exactly the bytes to send
			open().write(Arrays.copyOfRange(buffer, offset, offset + length));
		}
		catch (RuntimeException e)
		{
			throw failed("write", e);
		}
	}

	@Override
	public int read(byte[] buffer, int offset, int length) throws IOException
	{
		try
		{
			byte[] answer = new byte[length];
			int count = open().read(answer);
			System.arraycopy(answer, 0, buffer, offset, Math.min(count, length));
			return count;
		}
		catch (RuntimeException e)
		{
			throw failed("read", e);
		}
	}
}
