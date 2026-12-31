package it.lsoft.steambath.Commons;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ParametersTest
{
	@TempDir
	Path dir;
	private Path file;

	@BeforeEach
	void useTemporaryFile()
	{
		file = dir.resolve("config.txt");
		System.setProperty("steambath.config", file.toString());
	}

	private static Parameters read() throws IOException
	{
		return Parameters.getInstance("/conf/config.txt").rescan();
	}

	/** What a power cut left on the Pi on 2026-12-30: right size, all zeros. */
	@Test
	void recoversFromAFileFullOfZeros() throws IOException
	{
		Files.write(file, new byte[1204]);
		assertEquals(224, read().getStarry()[Parameters.RED][Parameters.MAX]);
		assertTrue(Files.readString(file).contains("[starry]"), "the file must be repaired");
		assertEquals(1204, Files.size(dir.resolve("config.txt.damaged")));
	}

	@Test
	void recoversFromAnEmptyFile() throws IOException
	{
		Files.write(file, new byte[0]);
		assertEquals(300, read().getDimAfterSecs());
	}

	@Test
	void keepsTheGoodValuesOfADamagedFile() throws IOException
	{
		Files.writeString(file, "[starry]\nredMax = 99\nredMin = x7\n\n[screen]\ndiagonalInches = 10.1\n");
		Parameters p = read();
		assertEquals(99, p.getStarry()[Parameters.RED][Parameters.MAX]);
		assertEquals(32, p.getStarry()[Parameters.RED][Parameters.MIN]);
		assertEquals(10.1, p.getScreenDiagonalInches());
	}

	@Test
	void aGoodFileIsLeftAlone() throws IOException
	{
		read();
		byte[] before = Files.readAllBytes(file);
		read();
		assertArrayEquals(before, Files.readAllBytes(file));
		assertFalse(Files.exists(dir.resolve("config.txt.damaged")));
	}

	/** The file of an installation made before [mini] existed. */
	@Test
	void anOlderFileGetsTheNewSettingsWithoutBeingCalledDamaged() throws IOException
	{
		read();
		String older = Files.readString(file).replaceAll("(?s)\\[mini\\]\\s+statusSecs = 30\\s*", "").replace("redMax = 224", "redMax = 99");
		assertFalse(older.contains("mini"));
		Files.writeString(file, older);
		Parameters p = read();
		assertEquals(30, p.getStatusSecs());
		assertEquals(99, p.getStarry()[Parameters.RED][Parameters.MAX]);
		assertTrue(Files.readString(file).contains("statusSecs"));
		assertFalse(Files.exists(dir.resolve("config.txt.damaged")));
	}

	@Test
	void keepsTheMusicSettingsAndTheUsersOwnStations() throws IOException
	{
		Parameters p = read();
		assertEquals(java.util.List.of("Deep Space One", "Drone Zone"), java.util.List.copyOf(p.getRadioStations().keySet()));
		p.saveMusic(35, "Native flute \u00e8");
		String text = Files.readString(file);
		Files.writeString(file, text.substring(0, text.indexOf("[radio]")) + "[radio]\nMine = https://example.org/a?b=c&d=1\n");
		p = read();
		assertEquals(java.util.Map.of("Mine", "https://example.org/a?b=c&d=1"), p.getRadioStations());
		assertEquals(35, p.getMusicVolume());
		assertEquals("Native flute \u00e8", p.getMusicChoice());
		assertFalse(Files.exists(dir.resolve("config.txt.damaged")));
	}

	@Test
	void keepsTheSettingsOfTheSecondPage() throws IOException
	{
		Parameters p = read();
		p.setHouseLight(255, 235, 190);
		p.setScreen(0, 6, 10.1);
		p.setStatusSecs(45);
		p.setLightsFadeLowerBound(Parameters.GREEN, "9");
		p.save();
		p = read();
		assertArrayEquals(new int[] { 255, 235, 190 }, p.getHouseLight());
		assertEquals(0, p.getDimAfterSecs());
		assertEquals(6, p.getDimDotMm());
		assertEquals(10.1, p.getScreenDiagonalInches());
		assertEquals(45, p.getStatusSecs());
		assertEquals(9, p.getLightsFadeLowerBound()[Parameters.GREEN]);
		assertFalse(Files.exists(dir.resolve("config.txt.damaged")));
	}
}
