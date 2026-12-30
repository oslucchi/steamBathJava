package it.lsoft.steambath;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Stream;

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

	/** Timers were packed wrongly by the old application: blank them where they were affected. */
	private static String withoutTimers(String line)
	{
		String[] f = line.split(" "); // set, unit, command, on, address, bytes
		boolean affected = !f[0].equals("0") && (f[2].equals("3") || f[2].equals("8"));
		return affected ? line.substring(0, line.length() - 12) + "------------" : line;
	}

	/** Decodes a timer as Timer::setDuration does in the Arduino firmware. */
	private static int[] decodeTimer(int[] timer)
	{
		int b0 = timer[Parameters.TMR_BYTE_0];
		int b1 = timer[Parameters.TMR_BYTE_1];
		return new int[] { b0 >> 6, ((b0 & 0b00111111) << 1) + ((b1 & 0b10000000) >> 7), b1 & 0b01111111 };
	}

	@Test
	void theArduinoReadsTheTimersThatWereSet() throws Exception
	{
		Parameters p = params();
		int[] fields = { Parameters.SECS, Parameters.MINS, Parameters.HOURS, Parameters.DAYS };
		int[] smaller = { Parameters.TENTH_OF_MILS, Parameters.SECS, Parameters.MINS, Parameters.HOURS };
		for (int[][] timers : new int[][][] { p.getStarryTimers(), p.getLightsTimers() })
		{
			for (int[] timer : timers)
			{
				for (int unit = 0; unit < 4; unit++)
				{
					for (int value = 1; value <= 127; value++)
					{
						java.util.Arrays.fill(timer, 0);
						timer[fields[unit]] = value;
						timer[smaller[unit]] = 127 - value;
						p.setTimers();
						assertArrayEquals(new int[] { unit, value, 127 - value }, decodeTimer(timer));
					}
				}
			}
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
		assertEquals(Stream.of(expected).map(I2CCommTest::withoutTimers).toList(),
				actual.stream().map(I2CCommTest::withoutTimers).toList());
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
	void sendsAgainAfterADisturbanceOrARejection() throws Exception
	{
		List<String> sent = new ArrayList<>();
		assertTrue(switchOn(new I2CTransport()
		{
			public void write(byte[] b, int off, int len) throws IOException
			{
				sent.add(HexFormat.of().formatHex(b, off, off + len));
				if (sent.size() == 1)
				{
					throw new IOException("Input/output error");
				}
			}

			public int read(byte[] b, int off, int len)
			{
				b[off] = 2;
				b[off + 1] = (byte) (sent.size() == 2 ? 0xFF : 0);
				return len;
			}
		}));
		assertEquals(List.of("04010501", "04010501", "04010501"), sent);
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
