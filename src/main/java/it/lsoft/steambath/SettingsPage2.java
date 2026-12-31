package it.lsoft.steambath;

import java.awt.Color;
import java.awt.Font;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

import it.lsoft.steambath.Commons.Parameters;
import it.lsoft.steambath.Commons.Stepper;

/** Second page of the settings. Saving and cancelling are done by SteambathConfiguration for both pages. */
public class SettingsPage2 extends JPanel
{
	private static final long serialVersionUID = 1L;

	private final Stepper red = new Stepper("Red", 0, 255, 5), green = new Stepper("Green", 0, 255, 5),
			blue = new Stepper("Blue", 0, 255, 5);
	private final Stepper dimAfter = new Stepper("Goes dark after, seconds (0 = never)", 0, 36000, 30);
	private final Stepper dot = new Stepper("Dot diameter, mm", 1, 50, 1);
	private final Stepper diagonal = new Stepper("Screen diagonal, inches", 3, 30, 0.1);
	private final Stepper statusSecs = new Stepper("Check the lights every, seconds", 5, 3600, 5);
	private final JLabel folder = new JLabel(), stations = new JLabel();

	public SettingsPage2()
	{
		setLayout(null);
		setBackground(Color.WHITE);
		setSize(600, 1024);
		title("Steam bath configuration", 1, 32);
		title("House light", 70, 24);
		place(110, red, green, blue);
		title("Dark screen", 300, 24);
		place(340, dimAfter, dot, diagonal);
		title("Lights controller", 530, 24);
		place(570, statusSecs);
		title("Music", 650, 24);
		note(folder, 690, 30);
		note(stations, 720, 90);
		note(new JLabel("<html>Volume and choice are on the main screen. Folder and stations are texts:"
				+ " they can be changed only in the settings file.</html>"), 815, 60);
	}

	private void title(String text, int y, int size)
	{
		JLabel l = new JLabel(text, SwingConstants.CENTER);
		l.setFont(new Font("Arsenal", Font.BOLD, size));
		l.setForeground(Color.DARK_GRAY);
		l.setBounds(36, y, 528, 40);
		add(l);
	}

	private void note(JLabel l, int y, int height)
	{
		l.setFont(new Font("Arsenal", Font.PLAIN, 18));
		l.setForeground(Color.DARK_GRAY);
		l.setVerticalAlignment(SwingConstants.TOP);
		l.setBounds(36, y, 528, height);
		add(l);
	}

	private void place(int y, Stepper... steppers)
	{
		for (Stepper s : steppers)
		{
			s.setLocation(36, y);
			add(s);
			y += 58;
		}
	}

	/** Shows the settings in use, forgetting any change not saved. */
	void show(Parameters p)
	{
		int[] rgb = p.getHouseLight();
		red.setValue(rgb[0]);
		green.setValue(rgb[1]);
		blue.setValue(rgb[2]);
		dimAfter.setValue(p.getDimAfterSecs());
		dot.setValue(p.getDimDotMm());
		diagonal.setValue(p.getScreenDiagonalInches());
		statusSecs.setValue(p.getStatusSecs());
		folder.setText("Folder: " + p.getMusicFolder());
		stations.setText("<html>Stations: " + String.join(", ", p.getRadioStations().keySet()) + "</html>");
	}

	void copyTo(Parameters p)
	{
		p.setHouseLight((int) red.getValue(), (int) green.getValue(), (int) blue.getValue());
		p.setScreen((int) dimAfter.getValue(), dot.getValue(), diagonal.getValue());
		p.setStatusSecs((int) statusSecs.getValue());
	}
}
