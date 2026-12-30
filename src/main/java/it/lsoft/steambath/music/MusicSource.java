package it.lsoft.steambath.music;

import java.io.IOException;
import java.nio.file.FileVisitOption;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import org.apache.log4j.Logger;

/** Something to listen to: a folder of files, or a radio station if folder is null. */
public record MusicSource(String name, Path folder, String url)
{
	private static final Logger logger = Logger.getLogger(MusicSource.class);
	private static final Set<String> AUDIO = Set.of("mp3", "m4a", "aac", "ogg", "oga", "opus", "flac", "wav", "wma");

	public boolean isRadio()
	{
		return folder == null;
	}

	/** Each subfolder with music in it, the files outside any subfolder, then the stations. */
	public static List<MusicSource> find(Path root, Map<String, String> stations)
	{
		List<MusicSource> found = new ArrayList<>();
		if (Files.isDirectory(root))
		{
			try (Stream<Path> children = Files.list(root))
			{
				children.filter(Files::isDirectory).filter(d -> !d.getFileName().toString().startsWith("."))
						.sorted().filter(d -> !tracks(d, Integer.MAX_VALUE).isEmpty())
						.forEach(d -> found.add(new MusicSource(d.getFileName().toString(), d, null)));
			}
			catch (IOException e)
			{
				logger.error("Cannot read " + root, e);
			}
			if (!tracks(root, 1).isEmpty())
			{
				found.add(new MusicSource("Other music", root, null));
			}
		}
		stations.forEach((name, url) -> found.add(new MusicSource(name, null, url)));
		return found;
	}

	/** The files to play, in no particular order. */
	List<Path> tracks()
	{
		return tracks(folder, name.equals("Other music") ? 1 : Integer.MAX_VALUE);
	}

	private static List<Path> tracks(Path dir, int depth)
	{
		try (Stream<Path> files = Files.walk(dir, depth, FileVisitOption.FOLLOW_LINKS))
		{
			return new ArrayList<>(files.filter(MusicSource::isAudio).toList());
		}
		catch (IOException | RuntimeException e) // walk reports unreadable folders with an unchecked exception
		{
			logger.error("Cannot read " + dir, e);
			return new ArrayList<>();
		}
	}

	private static boolean isAudio(Path file)
	{
		String name = file.getFileName().toString();
		return !name.startsWith(".") && AUDIO.contains(name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT))
				&& Files.isRegularFile(file);
	}
}
