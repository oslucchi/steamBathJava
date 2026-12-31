package it.lsoft.steambath;

import java.util.HexFormat;

import org.apache.log4j.Logger;

/** Stands in for the Arduino on a development PC (-Dsteambath.simulate=true). */
public class SimulatedTransport implements I2CTransport
{
	private static final Logger logger = Logger.getLogger(SimulatedTransport.class);

	private final byte[][] state = new byte[3][6]; // [unit] on, mode, fading, red, green, blue
	private byte[] answer = { 2, 0 };

	@Override
	public void write(byte[] buffer, int offset, int length)
	{
		logger.info("SIMULATED I2C write: " + HexFormat.ofDelimiter(" ").formatHex(buffer, offset, offset + length));
		answer = new byte[] { 2, 0 };
		byte[] unit = state[buffer[offset + 1]];
		switch (buffer[offset + 2])
		{
		case I2CComm.LEDRGB_GET_ACTUAL:
			answer = new byte[] { 8, 0, unit[3], unit[4], unit[5], unit[0], unit[1], unit[2] };
			break;
		case I2CComm.LEDRGB_SET_MANUAL:
			System.arraycopy(buffer, offset + 3, unit, 3, 3);
			unit[1] = 0;
			break;
		case I2CComm.LEDRGB_SET_AUTO:
			unit[1] = 1;
			break;
		case I2CComm.LEDRGB_SWITCH_ON_OFF:
			unit[0] = buffer[offset + 3];
			break;
		case I2CComm.LEDRGB_FADE_IN_OUT:
			unit[2] = buffer[offset + 4];
			break;
		default:
			break;
		}
	}

	@Override
	public int read(byte[] buffer, int offset, int length)
	{
		System.arraycopy(answer, 0, buffer, offset, answer.length);
		return length;
	}
}
