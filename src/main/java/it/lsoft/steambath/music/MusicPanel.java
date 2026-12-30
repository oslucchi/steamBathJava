package it.lsoft.steambath.music;

import java.awt.Color;
import java.awt.EventQueue;
import java.awt.Font;
import java.nio.file.Path;
import java.util.List;

import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;
import javax.swing.Timer;

import it.lsoft.steambath.Commons.Parameters;

/** The music controls of the main screen. */
public class MusicPanel extends JPanel implements MusicPlayer.Listener
{
	private static final long serialVersionUID = 1L;
	private static final int FADE_MS = 2500;
	private static final int VOLUME_STEP = 5;

	private final transient Parameters parms;
	private final transient MusicPlayer player;
	private final JToggleButton music = new JToggleButton("Music");
	private final JButton previous = new JButton("\u25C0"), following = new JButton("\u25B6"), next = new JButton("Next");
	private final JButton quieter = new JButton("\u2212"), louder = new JButton("+");
	private final JLabel name = new JLabel("", SwingConstants.CENTER), title = new JLabel(), volumeText = new JLabel("", SwingConstants.CENTER);
	private transient List<MusicSource> sources;
	private transient MusicSource chosen; // null if there is nothing to play
	private int volume;
	private String notice = ""; // shown before the title
	/** Changing the choice repeatedly plays only the last one. */
	private final Timer playSoon = new Timer(700, e -> play());
	private final Timer saveSoon = new Timer(2000, e -> save());

	public MusicPanel(Parameters parms)
	{
		this.parms = parms;
		player = new MusicPlayer(Path.of(System.getProperty("java.io.tmpdir"), "steambath-" + System.getProperty("user.name")), FADE_MS, this);
		volume = Math.clamp(parms.getMusicVolume(), 0, 100);
		playSoon.setRepeats(false);
		saveSoon.setRepeats(false);

		setLayout(null);
		setBackground(Color.WHITE);
		setSize(548, 156);
		place(music, 0, 0, 146, 48, "Arsenal", 18);
		place(previous, 160, 0, 48, 48, "Dialog", 18);
		place(name, 212, 0, 188, 48, "Arsenal", 20);
		place(following, 404, 0, 48, 48, "Dialog", 18);
		place(next, 466, 0, 82, 48, "Arsenal", 18);
		place(title, 0, 56, 548, 30, "Arsenal", 18);
		place(quieter, 160, 94, 48, 48, "Dialog", 22);
		place(volumeText, 212, 94, 188, 48, "Arsenal", 18);
		place(louder, 404, 94, 48, 48, "Dialog", 22);

		music.addActionListener(e -> musicTapped());
		previous.addActionListener(e -> choose(-1));
		following.addActionListener(e -> choose(1));
		next.addActionListener(e -> {
			notice = "";
			player.next();
		});
		quieter.addActionListener(e -> changeVolume(-VOLUME_STEP));
		louder.addActionListener(e -> changeVolume(VOLUME_STEP));

		look();
		chosen = sources.stream().filter(s -> s.name().equals(parms.getMusicChoice())).findFirst()
				.orElse(sources.isEmpty() ? null : sources.getFirst());
		refresh();
	}

	private void place(javax.swing.JComponent c, int x, int y, int w, int h, String font, int size)
	{
		c.setBounds(x, y, w, h);
		c.setFont(new Font(font, Font.PLAIN, size));
		c.setForeground(Color.DARK_GRAY);
		if (c instanceof AbstractButton b)
		{
			b.setBackground(Color.WHITE);
			b.setFocusable(false);
			b.setMargin(new java.awt.Insets(0, 0, 0, 0));
		}
		add(c);
	}

	/** New folders appear without restarting the application. */
	private void look()
	{
		sources = MusicSource.find(parms.getMusicFolder(), parms.getRadioStations());
	}

	private void refresh()
	{
		name.setText(chosen == null ? "No music found" : chosen.name());
		volumeText.setText("Volume " + volume);
		quieter.setEnabled(volume > 0);
		louder.setEnabled(volume < 100);
		// a station decides by itself what comes next
		next.setEnabled(music.isSelected() && chosen != null && !chosen.isRadio());
	}

	private void musicTapped()
	{
		notice = "";
		if (music.isSelected())
		{
			look();
			if (chosen == null || !sources.contains(chosen))
			{
				chosen = sources.isEmpty() ? null : sources.getFirst();
			}
			play();
		}
		else
		{
			playSoon.stop();
			player.stop();
			title.setText("");
		}
		refresh();
	}

	private void play()
	{
		if (chosen == null)
		{
			music.setSelected(false);
			title.setText("Copy some music to " + parms.getMusicFolder());
			refresh();
			return;
		}
		title.setText("Starting...");
		player.play(chosen, volume);
	}

	private void choose(int step)
	{
		notice = "";
		look();
		if (!sources.isEmpty())
		{
			int now = sources.indexOf(chosen);
			chosen = sources.get(now < 0 ? 0 : Math.floorMod(now + step, sources.size()));
			saveSoon.restart();
			title.setText("");
			if (music.isSelected())
			{
				playSoon.restart();
			}
		}
		refresh();
	}

	private void changeVolume(int step)
	{
		volume = Math.clamp(volume + step, 0, 100);
		player.setVolume(volume);
		saveSoon.restart();
		refresh();
	}

	private void save()
	{
		parms.saveMusic(volume, chosen == null ? "" : chosen.name());
	}

	@Override
	public void playing(String what)
	{
		EventQueue.invokeLater(() -> {
			if (music.isSelected() && !playSoon.isRunning())
			{
				title.setText(notice + what);
			}
		});
	}

	@Override
	public void failed(MusicSource source, String reason)
	{
		EventQueue.invokeLater(() -> {
			if (!music.isSelected() || !source.equals(chosen) || playSoon.isRunning())
			{
				return; // something else has been chosen meanwhile
			}
			MusicSource folder = sources.stream().filter(s -> !s.isRadio()).findFirst().orElse(null);
			if (source.isRadio() && folder != null && !reason.startsWith("The music player"))
			{
				// not saved: next time the station may work again
				chosen = folder;
				notice = source.name() + " is not available. ";
				play();
			}
			else
			{
				music.setSelected(false);
				title.setText(reason.startsWith("The music player") ? reason : "Cannot play " + source.name());
			}
			refresh();
		});
	}
}
