package it.lsoft.steambath;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import it.lsoft.steambath.Commons.Parameters;

class I2CCommTest
{
	@TempDir
	Path dir;

	private Parameters params() throws IOException
	{
		System.setProperty("steambath.config", dir.resolve("config.txt").toString());
		return Parameters.getInstance("/conf/config.txt").rescan();
	}

	/** Answers every read with the given status and records what is written. */
	private static class FakeArduino implements I2CTransport
	{
		final List<String> sent = new ArrayList<>();
		final int status;
		int reads = 0;

		FakeArduino(int status)
		{
			this.status = status;
		}

		public void write(byte[] b, int off, int len)
		{
			sent.add("8 " + HexFormat.of().formatHex(b, off, off + len));
		}

		public int read(byte[] b, int off, int len)
		{
			reads++;
			b[off] = 2;
			b[off + 1] = (byte) status;
			return len;
		}
	}

	/** The reference file was recorded by running the pre-upgrade code (develop, c23f35a). */
	@Test
	void framesAreByteIdenticalToTheOldApplication() throws Exception
	{
		String[] expected;
		try (var in = getClass().getResourceAsStream("/i2c-frames-develop-c23f35a.txt"))
		{
			expected = new String(in.readAllBytes(), StandardCharsets.UTF_8).strip().split("\n");
		}
		Parameters p = params();
		FakeArduino arduino = new FakeArduino(0);
		I2CComm comm = new I2CComm(arduino);
		List<String> actual = new ArrayList<>();
		for (int set = 0; set < 4; set++)
		{
			if (set > 0)
			{
				int[][][] timers = { p.getStarryTimers(), p.getLightsTimers() };
				for (int u = 0; u < 2; u++)
				{
					for (int k = 0; k < 3; k++)
					{
						int[] r = timers[u][k];
						r[Parameters.DAYS] = set == 3 ? 5 + k : 0;
						r[Parameters.HOURS] = set == 2 ? 7 + k + u : set == 3 ? 13 : 0;
						r[Parameters.MINS] = set == 1 ? 31 + k + u : 41;
						r[Parameters.SECS] = 59 - k;
						r[Parameters.TENTH_OF_MILS] = 99 + k;
					}
				}
				p.setTimers();
				p.setLightsFadeTimers(0, "" + (61 * set + 200));
				p.setLightsFadeTimers(1, "" + (119 * set));
				p.setLightsManual(0, 255 - set);
			}
			for (byte unit = 1; unit <= 2; unit++)
			{
				for (byte cmd = 2; cmd <= 9; cmd++)
				{
					for (int on = 0; on < 2; on++)
					{
						arduino.sent.clear();
						assertTrue(comm.prepareCommand(I2CComm.I2C_LIGHTS_AND_STEAM, unit, cmd,
								new byte[] { (byte) on, (byte) (on * unit), 0, 0 }, p));
						actual.add(set + " " + unit + " " + cmd + " " + on + " " + String.join("|", arduino.sent));
					}
				}
			}
		}
		assertEquals(128, expected.length);
		assertEquals(List.of(expected), actual);
	}

	private boolean switchOn(I2CTransport t) throws Exception
	{
		return new I2CComm(t).prepareCommand(I2CComm.I2C_LIGHTS_AND_STEAM, I2CComm.CTRLID_RGBSTRIPE,
				I2CComm.LEDRGB_SWITCH_ON_OFF, new byte[] { 1 }, params());
	}

	@Test
	void givesUpWhenTheArduinoIsNeverReadyOrAnswersGarbage()
	{
		for (int status : new int[] { 0xFE, 0x42 })
		{
			FakeArduino arduino = new FakeArduino(status);
			assertTimeoutPreemptively(Duration.ofSeconds(5), () -> assertFalse(switchOn(arduino)));
			assertEquals(10, arduino.reads);
		}
	}

	@Test
	void survivesAMissingArduino() throws Exception
	{
		assertFalse(switchOn(new I2CTransport()
		{
			public void write(byte[] b, int off, int len) throws IOException
			{
				throw new IOException("no device");
			}

			public int read(byte[] b, int off, int len) throws IOException
			{
				throw new IOException("no device");
			}
		}));
	}

	@Test
	void savedSettingsAreReadBack() throws Exception
	{
		Parameters p = params();
		p.setLightsTimers(Parameters.RED, Parameters.TENTH_OF_MILS, "77");
		p.setHumidity(61);
		p.setTemperature(42);
		p.setTimer(23);
		p.save();
		Parameters q = p.rescan();
		assertEquals(77, q.getLightsTimers()[Parameters.RED][Parameters.TENTH_OF_MILS]);
		assertEquals(61, q.getHumidity());
		assertEquals(42, q.getTemperature());
		assertEquals(23, q.getTimer());
	}
}
