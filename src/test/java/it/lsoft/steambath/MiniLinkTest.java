package it.lsoft.steambath;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

class MiniLinkTest
{
	private final AtomicInteger told = new AtomicInteger();

	/** Gives the same answer to everything, or fails if there is none. */
	private static class Mini implements I2CTransport
	{
		volatile byte[] answer;
		final List<Integer> askedUnits = Collections.synchronizedList(new ArrayList<>());

		Mini(int... answer)
		{
			answer(answer);
		}

		void answer(int... bytes)
		{
			byte[] b = new byte[bytes.length];
			for (int i = 0; i < b.length; i++)
				b[i] = (byte) bytes[i];
			answer = b;
		}

		public void write(byte[] b, int off, int len) throws IOException
		{
			if (answer.length == 0)
				throw new IOException("no device");
			assertArrayEquals(new byte[] { 3, b[off + 1], 1 }, java.util.Arrays.copyOfRange(b, off, off + len));
			askedUnits.add((int) b[off + 1]);
		}

		public int read(byte[] b, int off, int len)
		{
			System.arraycopy(answer, 0, b, off, answer.length);
			return len;
		}
	}

	private record Both(LightStatus stripe, LightStatus starry)
	{
	}

	private static Both ask(MiniLink link) throws InterruptedException
	{
		BlockingQueue<Both> result = new ArrayBlockingQueue<>(1);
		link.askStatus((a, b) -> result.add(new Both(a, b)));
		return result.poll(3, TimeUnit.SECONDS);
	}

	@Test
	void reportsTheStateOfBothUnits() throws Exception
	{
		Mini mini = new Mini(8, 0, 10, 20, 255, 1, 0, 2);
		LightStatus expected = new LightStatus(true, false, true, 10, 20, 255);
		assertEquals(new Both(expected, expected), ask(new MiniLink(new I2CComm(mini), told::incrementAndGet)));
		assertEquals(List.of(1, 2), mini.askedUnits);
	}

	@Test
	void doesNotKeepAskingTheOldFirmware() throws Exception
	{
		Mini mini = new Mini(5, 0, 10, 20, 30);
		MiniLink link = new MiniLink(new I2CComm(mini), told::incrementAndGet);
		assertNull(ask(link));
		assertNull(ask(link));
		assertEquals(1, told.get());
		assertEquals(List.of(1), mini.askedUnits);
	}

	@Test
	void recoversWhenTheMiniIsBack() throws Exception
	{
		Mini mini = new Mini();
		MiniLink link = new MiniLink(new I2CComm(mini), told::incrementAndGet);
		assertEquals(new Both(null, null), ask(link));
		mini.answer(2, 0); // an acknowledgement is not a status
		assertEquals(new Both(null, null), ask(link));
		mini.answer(8, 0, 0, 0, 0, 0, 1, 0);
		assertEquals(new LightStatus(false, true, false, 0, 0, 0), ask(link).stripe());
	}

	@Test
	void stopsAtTheFirstCommandNotConfirmed() throws Exception
	{
		List<Integer> sent = Collections.synchronizedList(new ArrayList<>());
		BlockingQueue<Boolean> result = new ArrayBlockingQueue<>(1);
		new MiniLink(new I2CComm(new Mini()), told::incrementAndGet).send(
				List.of(() -> sent.add(1), () -> !sent.add(2), () -> sent.add(3)), result::add);
		assertEquals(false, result.poll(3, TimeUnit.SECONDS));
		assertEquals(List.of(1, 2), sent);
	}

	@Test
	void recognisesTheHouseLight()
	{
		int[] white = { 255, 240, 200 };
		assertTrue(new LightStatus(true, false, false, 255, 240, 200).shows(white));
		assertFalse(new LightStatus(false, false, false, 255, 240, 200).shows(white), "off");
		assertFalse(new LightStatus(true, true, false, 255, 240, 200).shows(white), "passing by in auto");
		assertFalse(new LightStatus(true, false, true, 255, 240, 200).shows(white), "fading");
		assertFalse(new LightStatus(true, false, false, 32, 8, 48).shows(white), "another colour");
	}
}
