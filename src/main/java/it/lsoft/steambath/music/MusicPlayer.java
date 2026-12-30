package it.lsoft.steambath.music;

import java.io.BufferedReader;
import java.io.IOException;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.log4j.Logger;

/**
 * Plays music through a separate program, mpv, driven over its JSON socket. mpv is
 * started the first time it is needed. Everything here runs on one background thread.
 */
public class MusicPlayer
{
	private static final Logger logger = Logger.getLogger(MusicPlayer.class);
	private static final int STEP_MS = 50;
	private static final int START_TIMEOUT_SECS = 20;
	private static final Pattern TITLE = Pattern.compile("\"data\":\"((?:[^\"\\\\]|\\\\.)*)\"");
	private static final Pattern ESCAPE = Pattern.compile("\\\\(u([0-9a-fA-F]{4})|.)");

	public interface Listener
	{
		void playing(String title);

		/** Nothing could be played, or the player died. The music is off. */
		void failed(MusicSource source, String reason);
	}

	private final Listener listener; // called on the background thread
	private final Path runDir;
	private final Path socket;
	private final int fadeMs;
	private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor(r -> {
		Thread t = new Thread(r, "music");
		t.setDaemon(true);
		return t;
	});

	private volatile Process mpv;
	private SocketChannel channel;
	private MusicSource source; // null = music off
	private boolean started, audible;
	private ScheduledFuture<?> startTimeout, fader;
	private double level = 0; // volume mpv has now
	private int volume;

	public MusicPlayer(Path runDir, int fadeMs, Listener listener)
	{
		this.runDir = runDir;
		this.socket = runDir.resolve("mpv.sock");
		this.fadeMs = fadeMs;
		this.listener = listener;
		Runtime.getRuntime().addShutdownHook(new Thread(() -> {
			Process p = mpv;
			if (p != null)
			{
				p.destroy();
			}
		}));
		worker.execute(this::quitLeftover);
	}

	public void play(MusicSource what, int atVolume)
	{
		worker.execute(() -> {
			volume = atVolume;
			source = what;
			try
			{
				start(what);
			}
			catch (IOException | RuntimeException e)
			{
				logger.error("Cannot play " + what, e);
				fail(mpv == null ? "The music player (mpv) is not installed" : "The music player does not work");
			}
		});
	}

	public void stop()
	{
		worker.execute(() -> {
			source = null;
			cancel(startTimeout);
			fadeTo(0);
		});
	}

	public void next()
	{
		worker.execute(() -> {
			if (source != null)
			{
				send("playlist-next");
			}
		});
	}

	public void setVolume(int newVolume)
	{
		worker.execute(() -> {
			volume = newVolume;
			if (source != null && audible)
			{
				fadeTo(volume);
			}
		});
	}

	private void start(MusicSource what) throws IOException
	{
		connect();
		cancel(fader);
		level = 0;
		started = false;
		audible = false;
		send("set_property", "volume", 0);
		if (what.isRadio())
		{
			send("loadfile", what.url());
		}
		else
		{
			List<Path> tracks = what.tracks();
			Collections.shuffle(tracks);
			Path list = runDir.resolve("playlist.m3u8");
			Files.write(list, tracks.stream().map(t -> t.toAbsolutePath().toString())
					.filter(t -> t.indexOf('\n') < 0).toList());
			send("loadlist", list.toString());
		}
		cancel(startTimeout);
		startTimeout = worker.schedule(() -> fail("no answer"), START_TIMEOUT_SECS, TimeUnit.SECONDS);
	}

	private void fail(String reason)
	{
		MusicSource failed = source;
		source = null;
		cancel(startTimeout);
		cancel(fader);
		send("stop");
		if (failed != null)
		{
			logger.warn("Cannot play '" + failed.name() + "': " + reason);
			listener.failed(failed, reason);
		}
	}

	private static void cancel(ScheduledFuture<?> f)
	{
		if (f != null)
		{
			f.cancel(false);
		}
	}

	/** Moves the volume gradually; once silent with the music off, stops playing. */
	private void fadeTo(int goal)
	{
		cancel(fader);
		double step = Math.max(1, Math.abs(goal - level)) * STEP_MS / Math.max(STEP_MS, fadeMs);
		fader = worker.scheduleWithFixedDelay(() -> {
			level = level < goal ? Math.min(goal, level + step) : Math.max(goal, level - step);
			send("set_property", "volume", level);
			if (level == goal)
			{
				cancel(fader);
				if (source == null)
				{
					send("stop");
				}
			}
		}, 0, STEP_MS, TimeUnit.MILLISECONDS);
	}

	private void connect() throws IOException
	{
		if (mpv != null && mpv.isAlive() && channel != null && channel.isOpen())
		{
			return;
		}
		Files.createDirectories(runDir);
		quitLeftover();
		mpv = null;
		Files.deleteIfExists(socket);

		// -Dsteambath.mpv="/path/to/mpv --ao=null" for tests
		List<String> cmd = new ArrayList<>(Arrays.asList(System.getProperty("steambath.mpv", "mpv").split(" ")));
		cmd.addAll(List.of("--no-config", "--idle=yes", "--no-video", "--audio-display=no", "--no-terminal", "--ytdl=no",
				"--loop-playlist=inf", "--network-timeout=10", "--volume=0", "--input-ipc-server=" + socket));
		if (Files.exists(Path.of("/proc/asound/Headphones")))
		{
			// the Pi's headphone jack: sound card numbers can change at every boot
			cmd.add("--audio-device=alsa/plughw:CARD=Headphones,DEV=0");
		}
		Process p = new ProcessBuilder(cmd).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
		mpv = p;
		for (int i = 0; ; i++)
		{
			SocketChannel c = SocketChannel.open(StandardProtocolFamily.UNIX);
			try
			{
				c.connect(UnixDomainSocketAddress.of(socket));
				channel = c;
				break;
			}
			catch (IOException e)
			{
				c.close();
				if (i == 100 || !p.isAlive())
				{
					p.destroy();
					throw new IOException("mpv does not listen on " + socket, e);
				}
				pause(100);
			}
		}
		SocketChannel events = channel;
		Thread reader = new Thread(() -> read(p, events), "music-events");
		reader.setDaemon(true);
		reader.start();
		send("observe_property", 1, "media-title");
	}

	/** One left playing by an application that was killed. */
	private void quitLeftover()
	{
		try (SocketChannel old = SocketChannel.open(StandardProtocolFamily.UNIX))
		{
			old.connect(UnixDomainSocketAddress.of(socket));
			old.write(ByteBuffer.wrap("{\"command\":[\"quit\"]}\n".getBytes(StandardCharsets.UTF_8)));
			logger.warn("Stopped a music player left behind");
			pause(300);
		}
		catch (IOException e)
		{
			// the normal case: nobody there
		}
	}

	private static void pause(int ms) throws IOException
	{
		try
		{
			Thread.sleep(ms);
		}
		catch (InterruptedException e)
		{
			throw new IOException(e);
		}
	}

	private void read(Process p, SocketChannel from)
	{
		try (BufferedReader in = new BufferedReader(Channels.newReader(from, StandardCharsets.UTF_8)))
		{
			for (String line; (line = in.readLine()) != null; )
			{
				String event = line;
				worker.execute(() -> handle(event));
			}
		}
		catch (IOException e)
		{
			logger.warn("Lost the music player: " + e.getMessage());
		}
		worker.execute(() -> {
			if (p == mpv)
			{
				channel = null;
				p.destroy();
				fail("The music player stopped");
			}
		});
	}

	private void handle(String line)
	{
		if (source == null)
		{
			return;
		}
		if (line.contains("\"event\":\"start-file\""))
		{
			started = true;
		}
		else if (line.contains("\"event\":\"playback-restart\"") && !audible)
		{
			audible = true;
			cancel(startTimeout);
			listener.playing("");
			send("get_property", "media-title");
			fadeTo(volume);
		}
		else if (line.contains("\"event\":\"idle\"") && started)
		{
			fail("nothing playable"); // every file or address failed
		}
		else if (audible && (line.contains("\"name\":\"media-title\"") || line.startsWith("{\"data\":\"")))
		{
			Matcher m = TITLE.matcher(line);
			if (m.find())
			{
				listener.playing(tidy(unescape(m.group(1))));
			}
		}
	}

	static String unescape(String json)
	{
		return ESCAPE.matcher(json).replaceAll(m -> Matcher.quoteReplacement(m.group(2) != null
				? String.valueOf((char) Integer.parseInt(m.group(2), 16))
				: switch (m.group(1))
				{
				case "n", "r", "t", "b", "f" -> " ";
				default -> m.group(1);
				}));
	}

	/** Files without a title show up as their file name. */
	static String tidy(String title)
	{
		return title.replaceFirst("(?i)\\.(mp3|m4a|aac|ogg|oga|opus|flac|wav|wma)$", "").replace('_', ' ').strip();
	}

	private void send(Object... command)
	{
		if (channel == null)
		{
			return;
		}
		StringBuilder json = new StringBuilder("{\"command\":[");
		for (int i = 0; i < command.length; i++)
		{
			json.append(i == 0 ? "" : ",");
			json.append(command[i] instanceof Number n ? n.toString()
					: '"' + command[i].toString().replace("\\", "\\\\").replace("\"", "\\\"") + '"');
		}
		ByteBuffer data = ByteBuffer.wrap(json.append("]}\n").toString().getBytes(StandardCharsets.UTF_8));
		try
		{
			while (data.hasRemaining())
			{
				channel.write(data);
			}
		}
		catch (IOException e)
		{
			logger.warn("Cannot talk to the music player: " + e.getMessage()); // read() notices and reports it
		}
	}
}
