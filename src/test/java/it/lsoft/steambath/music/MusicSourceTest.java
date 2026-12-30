package it.lsoft.steambath.music;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MusicSourceTest
{
	@TempDir
	Path root;

	private void file(String name) throws IOException
	{
		Path f = root.resolve(name);
		Files.createDirectories(f.getParent());
		Files.createFile(f);
	}

	private static List<String> names(List<MusicSource> sources)
	{
		return sources.stream().map(MusicSource::name).toList();
	}

	@Test
	void offersFoldersWithMusicThenLooseFilesThenStations() throws IOException
	{
		file("Native flute/Album 1/a.MP3");
		file("Native flute/b.flac");
		file("Native flute/cover.jpg");
		file("Ambient/c.ogg");
		file("Pictures/d.jpg");
		file(".trash/e.mp3");
		file("loose.mp3");
		List<MusicSource> found = MusicSource.find(root, Map.of("Radio", "http://x"));
		assertEquals(List.of("Ambient", "Native flute", "Other music", "Radio"), names(found));
		assertEquals(2, found.get(1).tracks().size());
		assertEquals(List.of(root.resolve("loose.mp3")), found.get(2).tracks());
		assertTrue(found.get(3).isRadio());
	}

	@Test
	void worksWithoutTheMusicFolder()
	{
		assertEquals(List.of("Radio"), names(MusicSource.find(root.resolve("nothing"), Map.of("Radio", "http://x"))));
	}

	@Test
	void showsReadableTitles()
	{
		assertEquals("Canyon \"Dawn\" \u00e8 1/2", MusicPlayer.unescape("Canyon \\\"Dawn\\\" \\u00e8 1\\/2"));
		assertEquals("slow river", MusicPlayer.tidy("slow_river.OGG"));
		assertEquals("Mr. Flute", MusicPlayer.tidy("Mr. Flute"));
	}
}
