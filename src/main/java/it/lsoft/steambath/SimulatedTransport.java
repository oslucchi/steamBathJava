package it.lsoft.steambath;

import java.util.HexFormat;

import org.apache.log4j.Logger;

/** Stands in for the Arduino on a development PC (-Dsteambath.simulate=true). */
public class SimulatedTransport implements I2CTransport
{
	private static final Logger logger = Logger.getLogger(SimulatedTransport.class);

	@Override
	public void write(byte[] buffer, int offset, int length)
	{
		logger.info("SIMULATED I2C write: " + HexFormat.ofDelimiter(" ").formatHex(buffer, offset, offset + length));
	}

	@Override
	public int read(byte[] buffer, int offset, int length)
	{
		buffer[offset] = 2;
		buffer[offset + 1] = 0;
		return length;
	}
}
