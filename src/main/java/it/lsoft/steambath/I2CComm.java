package it.lsoft.steambath;

import java.io.IOException;
import java.util.HexFormat;

import org.apache.log4j.Logger;


import it.lsoft.steambath.Commons.Parameters;

public class I2CComm {
	final static Logger logger = Logger.getLogger(I2CComm.class);

	public static final byte I2C_LIGHTS_AND_STEAM = 8;
    public static final byte I2C_WATER_AND_FANS = 7;

    public static final byte CTRLID_RGBSTRIPE = 1;
    public static final byte CTRLID_STARRYSKY = 2;
    public static final byte CTRLID_STEAM_POWER = 3;
    public static final byte CTRLID_STEAM_WATER_IN = 4;
    public static final byte CTRLID_STEAM_WATER_OUT = 5;
    public static final byte CTRLID_HUMIDITY_SENSOR = 6;

    public static final byte LEDRGB_GET_ACTUAL = 1;
    public static final byte LEDRGB_SET_MANUAL = 2;
    public static final byte LEDRGB_SET_AUTO = 3;
    public static final byte LEDRGB_SET_BRIGHTNESS = 4;
    public static final byte LEDRGB_SWITCH_ON_OFF = 5;
    public static final byte LEDRGB_SET_SPEED = 6;
    public static final byte LEDRGB_RESET_TIMERS = 7;
	public static final byte LEDRGB_SET_TIMERS = 8;
	public static final byte LEDRGB_FADE_IN_OUT = 9;
    
    public static final byte I2CCMD_ACK = (byte)0xFF;
    public static final byte I2CCMD_MASTER_START = 0x1;
    public static final byte I2CCMD_GET = 0x2;
    public static final byte I2CCMD_SET = 0x3;
    public static final byte I2CCMD_AUTO = 0x3;
    public static final byte I2CCMD_MANUAL = 0x3;
    
    private static final int MAX_ATTEMPTS = 10;
    private static final int MAX_SENDS = 3;

    private final I2CTransport transport;

    public I2CComm(I2CTransport transport)
    {
    	this.transport = transport;
    }

    public boolean prepareCommand(byte deviceId, byte unityId, byte cmdId, byte[] request, Parameters parms) 
    		throws IOException, InterruptedException
    {
    	byte len = -1;
		byte[] command = new byte[256];
		int[][] dummyArOfAr2 = null;
		int[][] dummyArOfAr1 = null;
		int[] dummyAr = null;
		
		if (unityId == CTRLID_RGBSTRIPE)
		{
			dummyArOfAr2 = parms.getLights();
			dummyArOfAr1 = parms.getLightsTimers();
			dummyAr = parms.getLightsManual();
		}
		else if (unityId == CTRLID_STARRYSKY)
		{
			dummyArOfAr2 = parms.getStarry();
			dummyArOfAr1 = parms.getStarryTimers();
			dummyAr = parms.getStarryManual();
		}

		/* 
		 * Protocol for a command over I2C:
		 * byte  0: Arduino device I2C BUS address
		 * byte  1: msg len excluding the I2C BUS address byte
		 * byte  2: control unit id among those handled by the device
		 * byte  3: command id
		 * bytes 4 -- end: command parameters
		 */
		command[0] = deviceId;
		command[2] = unityId;
		command[3] = cmdId;
		switch(cmdId)
		{
		case LEDRGB_SET_MANUAL:
			len = 6;
			command[4] = (byte) dummyAr[Parameters.RED];
			command[5] = (byte) dummyAr[Parameters.GREEN];
			command[6] = (byte) dummyAr[Parameters.BLUE];
			break;
			
		case LEDRGB_SET_AUTO: 
			len = 21;
			command[4] = (byte) dummyArOfAr2[Parameters.RED][Parameters.MAX];
			command[5] = (byte) dummyArOfAr2[Parameters.GREEN][Parameters.MAX];
			command[6] = (byte) dummyArOfAr2[Parameters.BLUE][Parameters.MAX];
			command[7] = (byte) dummyArOfAr2[Parameters.RED][Parameters.MIN];
			command[8] = (byte) dummyArOfAr2[Parameters.GREEN][Parameters.MIN];
			command[9] = (byte) dummyArOfAr2[Parameters.BLUE][Parameters.MIN];
			command[10] = (byte) dummyArOfAr2[Parameters.RED][Parameters.SPEED];
			command[11] = (byte) dummyArOfAr2[Parameters.GREEN][Parameters.SPEED];
			command[12] = (byte) dummyArOfAr2[Parameters.BLUE][Parameters.SPEED];
			command[13] = (byte) dummyArOfAr2[Parameters.RED][Parameters.ACT];
			command[14] = (byte) dummyArOfAr2[Parameters.GREEN][Parameters.ACT];
			command[15] = (byte) dummyArOfAr2[Parameters.BLUE][Parameters.ACT];
			command[16] = (byte) dummyArOfAr1[Parameters.RED][Parameters.TMR_BYTE_0];
			command[17] = (byte) dummyArOfAr1[Parameters.RED][Parameters.TMR_BYTE_1];
			command[18] = (byte) dummyArOfAr1[Parameters.GREEN][Parameters.TMR_BYTE_0];
			command[19] = (byte) dummyArOfAr1[Parameters.GREEN][Parameters.TMR_BYTE_1];
			command[20] = (byte) dummyArOfAr1[Parameters.BLUE][Parameters.TMR_BYTE_0];
			command[21] = (byte) dummyArOfAr1[Parameters.BLUE][Parameters.TMR_BYTE_1];
			break;
			
		case LEDRGB_SET_BRIGHTNESS:
			len = 6;
			if (unityId == CTRLID_RGBSTRIPE)
			{
				dummyAr = parms.getLightsManual();
			}
			else if (unityId == CTRLID_STARRYSKY)
			{
				dummyAr = parms.getStarryManual();
			}
			command[4] = (byte) dummyAr[Parameters.RED];
			command[5] = (byte) dummyAr[Parameters.GREEN];
			command[6] = (byte) dummyAr[Parameters.BLUE];
			break;
			
		case LEDRGB_SWITCH_ON_OFF:
			len = 4;
			command[4] = request[0];
			break;
			
		case LEDRGB_SET_SPEED:
			len = 6;
			if (unityId == CTRLID_RGBSTRIPE)
			{
				dummyArOfAr2 = parms.getLights();
			}
			else if (unityId == CTRLID_STARRYSKY)
			{
				dummyArOfAr2 = parms.getStarry();
			}
			command[4] = (byte) dummyArOfAr2[Parameters.RED][Parameters.SPEED];
			command[5] = (byte) dummyArOfAr2[Parameters.GREEN][Parameters.SPEED];
			command[6] = (byte) dummyArOfAr2[Parameters.BLUE][Parameters.SPEED];
			break;
			
		case LEDRGB_RESET_TIMERS:
			len = 3;
			break;
			
		case LEDRGB_SET_TIMERS:
			len = 9;
			if (unityId == CTRLID_RGBSTRIPE)
			{
				dummyArOfAr1 = parms.getLightsTimers();
			}
			else if (unityId == CTRLID_STARRYSKY)
			{
				dummyArOfAr1 = parms.getStarryTimers();
			}
			command[4] = (byte) dummyArOfAr1[Parameters.RED][Parameters.TMR_BYTE_0];
			command[5] = (byte) dummyArOfAr1[Parameters.RED][Parameters.TMR_BYTE_1];
			command[6] = (byte) dummyArOfAr1[Parameters.GREEN][Parameters.TMR_BYTE_0];
			command[7] = (byte) dummyArOfAr1[Parameters.GREEN][Parameters.TMR_BYTE_1];
			command[8] = (byte) dummyArOfAr1[Parameters.BLUE][Parameters.TMR_BYTE_0];
			command[9] = (byte) dummyArOfAr1[Parameters.BLUE][Parameters.TMR_BYTE_1];
			break;

		case LEDRGB_FADE_IN_OUT:
			len = 12;
			dummyAr = parms.getLightsFadeTimers();
			command[4] = request[0];
			command[5] = request[1];
			command[6] = (byte) ((1 << 6) | ((int)(dummyAr[0]/60) >> 1) & 0b00111111) ;
			command[7] = (byte) ((((int)(dummyAr[0]/60) & 0b00000001) << 7) | ((int)(dummyAr[0] % 60) & 0b01111111)); 
			command[8] = (byte) ((1 << 6) | (((int)dummyAr[1]/60) >> 1) & 0b00111111) ;
			command[9] = (byte) ((((int)(dummyAr[1]/60) & 0b00000001) << 7) | ((int)(dummyAr[1] % 60) & 0b01111111));
			if (request[0] == 1)
			{
				command[10] = (byte) (parms.getLightsFadeLowerBound()[Parameters.RED]);
				command[11] = (byte) (parms.getLightsFadeLowerBound()[Parameters.GREEN]);
				command[12] = (byte) (parms.getLightsFadeLowerBound()[Parameters.BLUE]);
			}
			else
			{
				command[10] = (byte) dummyArOfAr2[Parameters.RED][Parameters.MIN];
				command[11] = (byte) dummyArOfAr2[Parameters.GREEN][Parameters.MIN];
				command[12] = (byte) dummyArOfAr2[Parameters.BLUE][Parameters.MIN];
			}
			break;	
		}
		command[1] = len;
		
		String cmdStr = "";
		String sep = "";
		for(int i = 0; i <= command[1]; i++)
		{
			cmdStr += sep + (command[i] <0 ? command[i] + 256 : command[i]); 
			sep = " ";
		}
		logger.debug("Sending command: '" + cmdStr + "'");

		try {
			return sendCommand(command);
		}
		catch(Exception e)
		{
			logger.error("Command failed on ctrl " + deviceId, e);
			return false;
		}
    }
    
    /**
     * Sends a command, repeating it when it is lost on the way or rejected: a single
     * disturbance on the wires must not leave the lights on. All commands set a
     * state, so receiving one twice does no harm.
     *
     * @return false if the Arduino never became ready
     */
    public boolean sendCommand(byte[] cmd) throws IOException, InterruptedException
    {
    	return sendAndRead(cmd) != null;
    }

    /**
     * Asks a unit what it is doing.
     *
     * @return null if the firmware is too old to tell
     */
    public LightStatus readStatus(byte unityId) throws IOException, InterruptedException
    {
    	byte[] answer = sendAndRead(new byte[] { I2C_LIGHTS_AND_STEAM, 3, unityId, LEDRGB_GET_ACTUAL });
    	if (answer == null)
    	{
    		throw new IOException("no answer");
    	}
    	switch (answer[0])
    	{
    	case 8:
    		return new LightStatus(answer[5] != 0, answer[6] != 0, answer[7] != 0,
    				answer[2] & 0xFF, answer[3] & 0xFF, answer[4] & 0xFF);
    	case 5: // only the RGB values
    		return null;
    	default:
    		throw new IOException("unexpected status answer, " + answer[0] + " bytes long");
    	}
    }

    /** Lights a unit steadily with the given colour, whatever the settings say. It must also be switched on. */
    public boolean setColour(byte unityId, int[] rgb) throws IOException, InterruptedException
    {
    	return sendCommand(new byte[] { I2C_LIGHTS_AND_STEAM, 6, unityId, LEDRGB_SET_MANUAL,
    			(byte) rgb[0], (byte) rgb[1], (byte) rgb[2] });
    }

    private byte[] sendAndRead(byte[] cmd) throws IOException, InterruptedException
    {
    	for (int send = 1; ; send++)
    	{
    		try
    		{
    			return exchange(cmd);
    		}
    		catch (IOException e)
    		{
    			if (send == MAX_SENDS)
    			{
    				throw e;
    			}
    			logger.warn("Sending the command again: " + e.getMessage());
    			Thread.sleep(100);
    		}
    	}
    }

    /**
     * Writes the command and waits for the Arduino's status.
     * Response: byte 0 = length, byte 1 = status (0x00 ok, 0xFE not ready yet, 0xFF rejected).
     *
     * @return the answer, null if the Arduino never became ready
     */
    private byte[] exchange(byte[] cmd) throws IOException, InterruptedException
    {
		byte[] readBuffer = new byte[128];

		logger.trace("writing a total of " + cmd[1] + " bytes.");
		transport.write(cmd, 1, cmd[1]);

		for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++)
		{
			Thread.sleep(50);
			int bytesRead = transport.read(readBuffer, 0, readBuffer.length);
			if (bytesRead < 2)
			{
				logger.error("Short answer from the Arduino: " + bytesRead + " bytes");
				return null;
			}

			int status = readBuffer[1] & 0xFF;
			logger.trace("Message received. Status is " + status);
			switch (status)
			{
			case 0xFF:
				throw new IOException("rejected by the Arduino");

			case 0x00:
				logResponse(readBuffer);
				return readBuffer;

			case 0xFE:
				logger.trace("No answer ready yet, keep pushing");
				break;

			default:
				logger.warn("Unknown status " + status + ", retrying");
				break;
			}
		}
		logger.error("No answer received, command aborted");
		return null;
    }

    private void logResponse(byte[] response)
    {
    	int len = Math.min(response[0] & 0xFF, response.length);
    	if (len > 2)
    	{
    		logger.trace("Response is: " + HexFormat.ofDelimiter(" ").formatHex(response, 0, len));
    	}
    }
}
