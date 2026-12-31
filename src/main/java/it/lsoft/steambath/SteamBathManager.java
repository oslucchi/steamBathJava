package it.lsoft.steambath;

import java.awt.Color;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.imageio.ImageIO;
import javax.swing.ButtonGroup;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToggleButton;


// import chrriis.dj.nativeswing.swtimpl.components.JWebBrowser;
import it.lsoft.steambath.Commons.NumericField;
import it.lsoft.steambath.Commons.Parameters;
import it.lsoft.steambath.Commons.SlideSwitch;
import it.lsoft.steambath.Commons.TimerHandler;
import it.lsoft.steambath.Commons.VirtualKeyboard;
import it.lsoft.steambath.Commons.Visualizer;
import it.lsoft.steambath.music.MusicPanel;

import javax.swing.JRadioButton;
import javax.swing.JTextField;
import javax.swing.SwingConstants;

import org.apache.log4j.Logger;

public class SteamBathManager 
	extends JPanel
	implements  MouseListener, FocusListener, ActionListener
{
	final static Logger logger = Logger.getLogger(SteamBathManager.class);
	Parameters parms = Parameters.getInstance("/conf/config.txt");

	/**
	 * 
	 */
	private static final long serialVersionUID = 1L;
	private JRadioButton rdbtnLightsAuto, rdbtnLightsManual, rdbtnStarryAuto, rdbtnStarryManual;
	private JToggleButton starrySaveManual, lightsSaveManual;
	private JToggleButton tglbtnCabinLights, tglbtnStarrySky;
	private JToggleButton tglFade;
	private I2CComm i2c;
	private Visualizer v;
	private JTextField starryManRedVal;
	private JTextField starryManGreenVal;
	private JTextField starryManBlueVal;
	private JTextField lightsManRedVal;
	private JTextField lightsManGreenVal;
	private JTextField lightsManBlueVal;
//	private JWebBrowser wb;
	private VirtualKeyboard keyb;
	private boolean valuesChanged = false;
	private int iniValue;
	private final MiniLink link;
	private Unit starry, lights;
	private JLabel message;
	private boolean busy = false;
	private SlideSwitch houseLight;
	private int[] whiteInUse; // sent to the Mini
	private boolean cabinBefore = false; // were the cabin lights on when the house light replaced them?
	
	/**
	 * Create the application.
	 * @throws InterruptedException 
	 * @throws IOException 
	 * @throws UnsupportedBusNumberException 
	 */
	public SteamBathManager(I2CComm i2c) throws IOException, InterruptedException 
	{
		this.i2c = i2c;
		this.link = new MiniLink(i2c, () -> message.setText(""));
		initialize();
		for (JTextField field : new JTextField[] { starryManRedVal, starryManGreenVal, starryManBlueVal,
				lightsManRedVal, lightsManGreenVal, lightsManBlueVal })
		{
			NumericField.limit(field, 0, 255);
		}
	}

	public void setVisualizer(Visualizer v)
	{
		this.v = v;
	}
	
	/**
	 * Initialize the contents of the 
	 */
	private void initialize() 
	{
		setFont(new Font("Arsenal", Font.PLAIN, 14));
		setSize(600, 1024);
		setBackground(Color.WHITE);
		setLayout(null);
		
		BufferedImage myPicture = null;
		try {
			myPicture = ImageIO.read(getClass().getResourceAsStream("/images/settings20x20.png"));
		} 
		catch (IOException e) {
    		logger.error(e);
		}
		
		JLabel settingsIcon = new JLabel(new ImageIcon(myPicture));
		settingsIcon.setBounds(550, 10, 20, 20);
		settingsIcon.addMouseListener(this);
		settingsIcon.setName("settings");
		add(settingsIcon);
		
		JLabel dateAndTime = new JLabel(".");
		dateAndTime.setFont(new Font("Arsenal", Font.ITALIC, 44));
		dateAndTime.setBounds(22, 186, 548, 73);
		add(dateAndTime);
		TimerHandler tm = new TimerHandler(dateAndTime);
		tm.start();
		
		JLabel lblNewLabel = new JLabel("Edwin Jarvis, here to serve you");
		lblNewLabel.setFont(new Font("Arsenal", Font.PLAIN, 14));
		lblNewLabel.setBounds(52, 25, 247, 15);
		lblNewLabel.addMouseListener(this);
		lblNewLabel.setName("exitApp");
		add(lblNewLabel);

		tglFade = new JToggleButton("Fade");
		tglFade.setName("fadeLights");
		tglFade.setForeground(Color.DARK_GRAY);
		tglFade.setFont(new Font("Dialog", Font.PLAIN, 18));
		tglFade.setBackground(Color.WHITE);
		tglFade.setBounds(32, 536, 146, 48);
		tglFade.addActionListener(e -> fadeTapped());
		add(tglFade);

		tglbtnStarrySky = new JToggleButton("Starry sky");
		tglbtnStarrySky.setForeground(Color.DARK_GRAY);
		tglbtnStarrySky.setBackground(Color.WHITE);
		tglbtnStarrySky.setFont(new Font("Arsenal", Font.PLAIN, 18));
		tglbtnStarrySky.setBounds(32, 295, 146, 48);
		tglbtnStarrySky.addActionListener(e -> lightTapped(starry));
		tglbtnStarrySky.setName("starryCommand");
		add(tglbtnStarrySky);
		
		JLabel lblStarryManRed = new JLabel("Red");
		lblStarryManRed.setFont(new Font("Arsenal", Font.PLAIN, 14));
		lblStarryManRed.setBounds(282, 284, 41, 33);
		add(lblStarryManRed);
		JLabel lblStarryManGreen = new JLabel("Green");
		lblStarryManGreen.setFont(new Font("Arsenal", Font.PLAIN, 14));
		lblStarryManGreen.setBounds(376, 284, 41, 33);
		add(lblStarryManGreen);
		JLabel lblStarryManBlue = new JLabel("Blue");
		lblStarryManBlue.setFont(new Font("Arsenal", Font.PLAIN, 14));
		lblStarryManBlue.setBounds(473, 284, 41, 33);
		add(lblStarryManBlue);
		starryManRedVal = new JTextField();
		starryManRedVal.setHorizontalAlignment(SwingConstants.RIGHT);
		starryManRedVal.setFont(new Font("Arsenal", Font.PLAIN, 18));
		starryManRedVal.setColumns(10);
		starryManRedVal.setBounds(316, 284, 48, 33);
		starryManRedVal.addActionListener(this);
		starryManRedVal.addFocusListener(this);
		starryManRedVal.setText(String.valueOf(parms.getStarryManual()[Parameters.RED]));
		add(starryManRedVal);
		
		starryManGreenVal = new JTextField();
		starryManGreenVal.setHorizontalAlignment(SwingConstants.RIGHT);
		starryManGreenVal.setFont(new Font("Arsenal", Font.PLAIN, 18));
		starryManGreenVal.setColumns(10);
		starryManGreenVal.setBounds(417, 284, 48, 33);
		starryManGreenVal.addActionListener(this);
		starryManGreenVal.addFocusListener(this);
		starryManGreenVal.setText(String.valueOf(parms.getStarryManual()[Parameters.GREEN]));
		add(starryManGreenVal);
		
		starryManBlueVal = new JTextField();
		starryManBlueVal.setHorizontalAlignment(SwingConstants.RIGHT);
		starryManBlueVal.setFont(new Font("Arsenal", Font.PLAIN, 18));
		starryManBlueVal.setColumns(10);
		starryManBlueVal.setBounds(510, 284, 48, 33);
		starryManBlueVal.addActionListener(this);
		starryManBlueVal.addFocusListener(this);
		starryManBlueVal.setText(String.valueOf(parms.getStarryManual()[Parameters.BLUE]));
		add(starryManBlueVal);

		starrySaveManual = new JToggleButton("Save");
		starrySaveManual.setName("starrySaveManual");
		starrySaveManual.setForeground(Color.DARK_GRAY);
		starrySaveManual.setFont(new Font("Arsenal", Font.PLAIN, 18));
		starrySaveManual.setBackground(Color.WHITE);
		starrySaveManual.setBounds(375, 329, 109, 25);
		starrySaveManual.addActionListener(e -> saveManualTapped(starry));
		add(starrySaveManual);
		
		rdbtnStarryAuto = new JRadioButton("Auto");
		rdbtnStarryAuto.setForeground(Color.DARK_GRAY);
		rdbtnStarryAuto.setBackground(Color.WHITE);
		rdbtnStarryAuto.setSelected(true);
		rdbtnStarryAuto.setFont(new Font("Arsenal", Font.PLAIN, 18));
		rdbtnStarryAuto.setBounds(189, 291, 87, 23);
		rdbtnStarryAuto.addActionListener(e -> modeTapped(starry, true));
		add(rdbtnStarryAuto);
		
		rdbtnStarryManual = new JRadioButton("Manual");
		rdbtnStarryManual.setForeground(Color.DARK_GRAY);
		rdbtnStarryManual.setBackground(Color.WHITE);
		rdbtnStarryManual.setFont(new Font("Arsenal", Font.PLAIN, 18));
		rdbtnStarryManual.setBounds(189, 325, 87, 23);
		rdbtnStarryManual.addActionListener(e -> modeTapped(starry, false));
		add(rdbtnStarryManual);
		
		ButtonGroup bgStarry = new ButtonGroup();    
		bgStarry.add(rdbtnStarryAuto);
		bgStarry.add(rdbtnStarryManual);
		
		tglbtnCabinLights = new JToggleButton("Cabin lights");
		tglbtnCabinLights.setForeground(Color.DARK_GRAY);
		tglbtnCabinLights.setBackground(Color.WHITE);
		tglbtnCabinLights.setFont(new Font("Arsenal", Font.PLAIN, 18));
		tglbtnCabinLights.setBounds(32, 403, 146, 48);
		tglbtnCabinLights.addActionListener(e -> lightTapped(lights));
		tglbtnCabinLights.setName("lightsCommand");
		add(tglbtnCabinLights);
		
		JLabel lblLightsManRed = new JLabel("Red");
		lblLightsManRed.setFont(new Font("Arsenal", Font.PLAIN, 14));
		lblLightsManRed.setBounds(282, 403, 41, 33);
		add(lblLightsManRed);
		JLabel lblLightsManGreen = new JLabel("Green");
		lblLightsManGreen.setFont(new Font("Arsenal", Font.PLAIN, 14));
		lblLightsManGreen.setBounds(376, 403, 41, 33);
		add(lblLightsManGreen);
		JLabel lblLightsManBlue = new JLabel("Blue");
		lblLightsManBlue.setFont(new Font("Arsenal", Font.PLAIN, 14));
		lblLightsManBlue.setBounds(473, 403, 41, 33);
		add(lblLightsManBlue);
		lightsManRedVal = new JTextField();
		lightsManRedVal.setHorizontalAlignment(SwingConstants.RIGHT);
		lightsManRedVal.setFont(new Font("Arsenal", Font.PLAIN, 18));
		lightsManRedVal.setColumns(10);
		lightsManRedVal.setBounds(316, 403, 48, 33);
		lightsManRedVal.addActionListener(this);
		lightsManRedVal.addFocusListener(this);
		lightsManRedVal.setText(String.valueOf(parms.getLightsManual()[Parameters.RED]));
		add(lightsManRedVal);

		lightsManGreenVal = new JTextField();
		lightsManGreenVal.setHorizontalAlignment(SwingConstants.RIGHT);
		lightsManGreenVal.setFont(new Font("Arsenal", Font.PLAIN, 18));
		lightsManGreenVal.setColumns(10);
		lightsManGreenVal.setBounds(417, 403, 48, 33);
		lightsManGreenVal.addActionListener(this);
		lightsManGreenVal.addFocusListener(this);
		lightsManGreenVal.setText(String.valueOf(parms.getLightsManual()[Parameters.GREEN]));
		add(lightsManGreenVal);

		lightsManBlueVal = new JTextField();
		lightsManBlueVal.setHorizontalAlignment(SwingConstants.RIGHT);
		lightsManBlueVal.setFont(new Font("Arsenal", Font.PLAIN, 18));
		lightsManBlueVal.setColumns(10);
		lightsManBlueVal.setBounds(510, 403, 48, 33);
		lightsManBlueVal.addActionListener(this);
		lightsManBlueVal.addFocusListener(this);
		lightsManBlueVal.setText(String.valueOf(parms.getLightsManual()[Parameters.BLUE]));
		add(lightsManBlueVal);
		
		lightsSaveManual = new JToggleButton("Save");
		lightsSaveManual.setName("lightsSaveManual");
		lightsSaveManual.setForeground(Color.DARK_GRAY);
		lightsSaveManual.setFont(new Font("Arsenal", Font.PLAIN, 18));
		lightsSaveManual.setBackground(Color.WHITE);
		lightsSaveManual.setBounds(375, 448, 109, 25);
		lightsSaveManual.addActionListener(e -> saveManualTapped(lights));
		add(lightsSaveManual);

		rdbtnLightsAuto = new JRadioButton("Auto");
		rdbtnLightsAuto.setForeground(Color.DARK_GRAY);
		rdbtnLightsAuto.setBackground(Color.WHITE);
		rdbtnLightsAuto.setSelected(true);
		rdbtnLightsAuto.setFont(new Font("Arsenal", Font.PLAIN, 18));
		rdbtnLightsAuto.setBounds(189, 403, 87, 23);
		rdbtnLightsAuto.addActionListener(e -> modeTapped(lights, true));
		add(rdbtnLightsAuto);
		
		rdbtnLightsManual = new JRadioButton("Manual");
		rdbtnLightsManual.setForeground(Color.DARK_GRAY);
		rdbtnLightsManual.setBackground(Color.WHITE);
		rdbtnLightsManual.setFont(new Font("Arsenal", Font.PLAIN, 18));
		rdbtnLightsManual.setBounds(189, 436, 87, 23);
		rdbtnLightsManual.addActionListener(e -> modeTapped(lights, false));
		add(rdbtnLightsManual);

		ButtonGroup bgLights = new ButtonGroup();    
		bgLights.add(rdbtnLightsAuto);
		bgLights.add(rdbtnLightsManual);
		
		starry = new Unit(I2CComm.CTRLID_STARRYSKY, tglbtnStarrySky, rdbtnStarryAuto, rdbtnStarryManual,
				new JTextField[] { starryManRedVal, starryManGreenVal, starryManBlueVal }, starrySaveManual,
				lblStarryManRed, lblStarryManGreen, lblStarryManBlue);
		lights = new Unit(I2CComm.CTRLID_RGBSTRIPE, tglbtnCabinLights, rdbtnLightsAuto, rdbtnLightsManual,
				new JTextField[] { lightsManRedVal, lightsManGreenVal, lightsManBlueVal }, lightsSaveManual,
				lblLightsManRed, lblLightsManGreen, lblLightsManBlue);
		starry.showMode(true);
		lights.showMode(true);

		message = new JLabel("");
		message.setForeground(new Color(176, 0, 32));
		message.setFont(new Font("Arsenal", Font.PLAIN, 20));
		message.setBounds(32, 610, 548, 30);
		add(message);

		houseLight = new SlideSwitch("House light", this::houseLightTapped);
		houseLight.setFont(new Font("Arsenal", Font.PLAIN, 26));
		houseLight.setBounds(32, 76, 536, 88);
		add(houseLight);

		MusicPanel music = new MusicPanel(parms);
		music.setLocation(32, 664);
		add(music);
	}
	
	@Override
	public void mouseClicked(MouseEvent e)
	{
		if (e.getSource().getClass().getName().compareTo("javax.swing.JLabel") == 0)
		{
			JLabel source = (JLabel)e.getSource();
			switch(source.getName())
			{
			case "settings":
				((JPanel) v.getFrame("sm")).setVisible(false);
				((JPanel) v.getFrame("conf")).setVisible(true);
				
				break;
			case "exitApp":
				System.exit(0);
			}
		}
	}

	@Override
	public void mousePressed(MouseEvent e) {
		// TODO Auto-generated method stub
		
	}

	@Override
	public void mouseReleased(MouseEvent e) {
		// TODO Auto-generated method stub
		
	}

	@Override
	public void mouseEntered(MouseEvent e) {
		// TODO Auto-generated method stub
		
	}

	@Override
	public void mouseExited(MouseEvent e) {
		// TODO Auto-generated method stub
		
	}

	/** The controls of one light. */
	private static class Unit
	{
		final byte id;
		final JToggleButton toggle, save;
		final JRadioButton auto, manual;
		final JTextField[] rgb;
		final JLabel[] labels;
		boolean autoShown = true;

		Unit(byte id, JToggleButton toggle, JRadioButton auto, JRadioButton manual, JTextField[] rgb,
				JToggleButton save, JLabel... labels)
		{
			this.id = id;
			this.toggle = toggle;
			this.auto = auto;
			this.manual = manual;
			this.rgb = rgb;
			this.save = save;
			this.labels = labels;
		}

		void showMode(boolean isAuto)
		{
			autoShown = isAuto;
			(isAuto ? auto : manual).setSelected(true);
			save.setVisible(!isAuto);
			for (JTextField f : rgb)
				f.setVisible(!isAuto);
			for (JLabel l : labels)
				l.setVisible(!isAuto);
		}

		void enable(boolean enabled)
		{
			toggle.setEnabled(enabled);
			auto.setEnabled(enabled);
			manual.setEnabled(enabled);
			save.setEnabled(enabled);
		}
	}

	/** Called once the window is visible. */
	public void startWatchingMini()
	{
		link.askStatusEvery(parms.getStatusSecs(), this::showStatus);
	}

	/** Called after the settings have been saved. */
	public void settingsChanged()
	{
		int[] white = parms.getHouseLight();
		if (houseLight.isOn() && !Arrays.equals(white, whiteInUse))
		{
			whiteInUse = white;
			send(List.of(() -> i2c.setColour(lights.id, white)), () -> { });
		}
		startWatchingMini();
	}

	private void lightTapped(Unit u)
	{
		boolean on = u.toggle.isSelected();
		u.toggle.setSelected(!on); // changes only when the Mini confirms
		List<MiniLink.Command> commands = new ArrayList<>();
		if (on)
		{
			commands.addAll(modeCommands(u, u.autoShown));
		}
		commands.add(command(u, I2CComm.LEDRGB_SWITCH_ON_OFF, on ? 1 : 0));
		send(commands, () -> {
			u.toggle.setSelected(on);
			if (u == lights)
			{
				houseLight.setOn(false); // same lamps: the cabin lights take over
			}
		});
	}

	/** Bright white on the lamps of the cabin lights. Switching it off brings back what was there before. */
	private void houseLightTapped(boolean on)
	{
		List<MiniLink.Command> commands = new ArrayList<>();
		if (on)
		{
			boolean before = lights.toggle.isSelected();
			if (tglFade.isSelected())
			{
				commands.addAll(fadeCommands(false)); // or the Mini would soon change the colour
			}
			int[] white = parms.getHouseLight();
			whiteInUse = white;
			commands.add(() -> i2c.setColour(lights.id, white));
			commands.add(command(lights, I2CComm.LEDRGB_SWITCH_ON_OFF, 1));
			send(commands, () -> {
				cabinBefore = before;
				tglFade.setSelected(false);
				lights.toggle.setSelected(false);
				houseLight.setOn(true);
				link.askStatus(this::showStatus);
			});
			return;
		}
		boolean restore = cabinBefore;
		commands.addAll(restore ? modeCommands(lights, lights.autoShown)
				: List.of(command(lights, I2CComm.LEDRGB_SWITCH_ON_OFF, 0)));
		send(commands, () -> {
			houseLight.setOn(false);
			lights.toggle.setSelected(restore);
		});
	}

	private void modeTapped(Unit u, boolean auto)
	{
		if (auto && valuesChanged)
		{
			parms.save();
			valuesChanged = false;
		}
		if (!u.toggle.isSelected())
		{
			u.showMode(auto); // nothing to tell the Mini until the light goes on
			return;
		}
		u.showMode(u.autoShown); // changes only when the Mini confirms
		send(modeCommands(u, auto), () -> u.showMode(auto));
	}

	private void saveManualTapped(Unit u)
	{
		u.save.setSelected(false);
		for (int color = 0; color < 3; color++)
		{
			int value = NumericField.commit(u.rgb[color]); // same order as RED, GREEN, BLUE
			if (u == starry)
				parms.setStarryManual(color, value);
			else
				parms.setLightsManual(color, value);
		}
		parms.save();
		if (u.toggle.isSelected())
		{
			send(List.of(command(u, I2CComm.LEDRGB_SET_BRIGHTNESS)), () -> { });
		}
	}

	private void fadeTapped()
	{
		boolean on = tglFade.isSelected();
		tglFade.setSelected(!on);
		send(fadeCommands(on),
				() -> {
					tglFade.setSelected(on);
					link.askStatus(this::showStatus); // the end of the fading puts both lights in auto
				});
	}

	private List<MiniLink.Command> fadeCommands(boolean on)
	{
		return List.of(command(lights, I2CComm.LEDRGB_FADE_IN_OUT, on ? 1 : 0, on ? 2 : 0),
				command(starry, I2CComm.LEDRGB_FADE_IN_OUT, on ? 1 : 0, on ? 1 : 0));
	}

	private List<MiniLink.Command> modeCommands(Unit u, boolean auto)
	{
		return auto ? List.of(command(u, I2CComm.LEDRGB_SET_TIMERS), command(u, I2CComm.LEDRGB_SET_AUTO))
				: List.of(command(u, I2CComm.LEDRGB_SET_MANUAL));
	}

	private MiniLink.Command command(Unit u, byte cmdId, int... request)
	{
		byte[] bytes = new byte[4];
		for (int i = 0; i < request.length; i++)
		{
			bytes[i] = (byte) request[i];
		}
		return () -> i2c.prepareCommand(I2CComm.I2C_LIGHTS_AND_STEAM, u.id, cmdId, bytes, parms);
	}

	/** The controls are locked until the Mini has answered. */
	private void send(List<MiniLink.Command> commands, Runnable confirmed)
	{
		busy = true;
		updateEnabled();
		link.send(commands, ok -> {
			busy = false;
			if (ok)
			{
				confirmed.run();
				message.setText("");
			}
			else
			{
				message.setText("The lights did not respond, please try again");
				link.askStatus(this::showStatusAfterFailure);
			}
			updateEnabled();
		});
	}

	private void updateEnabled()
	{
		boolean fading = tglFade.isSelected();
		tglFade.setEnabled(!busy);
		houseLight.setEnabled(!busy);
		houseLight.repaint();
		// while fading the Mini decides by itself
		starry.enable(!busy && !fading);
		lights.enable(!busy && !fading);
	}

	private void showStatus(LightStatus stripe, LightStatus sky)
	{
		if (busy)
		{
			return; // older than what the user has just asked
		}
		if (stripe == null)
		{
			message.setText("The lights controller does not answer");
			return;
		}
		message.setText("");
		apply(stripe, sky);
	}

	/** Shows the real state but leaves the message about the failure on the screen. */
	private void showStatusAfterFailure(LightStatus stripe, LightStatus sky)
	{
		if (!busy && stripe != null)
		{
			apply(stripe, sky);
		}
	}

	private void apply(LightStatus stripe, LightStatus sky)
	{
		boolean fading = stripe.fading() || sky.fading();
		tglFade.setSelected(fading);
		boolean white = stripe.shows(parms.getHouseLight());
		if (white && !houseLight.isOn())
		{
			whiteInUse = parms.getHouseLight();
			cabinBefore = false; // found lit, for example after a restart of the application
		}
		houseLight.setOn(white);
		if (white)
		{
			lights.toggle.setSelected(false);
		}
		else
		{
			show(lights, stripe, fading);
		}
		show(starry, sky, fading);
		updateEnabled();
	}

	private static void show(Unit u, LightStatus s, boolean fading)
	{
		u.toggle.setSelected(s.on());
		// The mode means something only for a light that is on, and alternates by itself while fading
		if (s.on() && !fading && s.auto() != u.autoShown)
		{
			u.showMode(s.auto());
		}
	}

	@Override
	public void actionPerformed(ActionEvent e)
	{
		JTextField source = (JTextField)e.getSource();
		if (NumericField.commit(source) != iniValue)
		{
			valuesChanged = true;
		}
		this.requestFocus();
	}

	@Override
	public void focusGained(FocusEvent e) {
		JTextField source = (JTextField)e.getSource();
		iniValue = NumericField.commit(source);
		if (keyb != null)
			keyb.dispose();
		keyb = new VirtualKeyboard();
		int x = source.getX();
		if (x + keyb.getSize().width > getSize().getWidth())
		{
			x = (int) (getSize().getWidth() - keyb.getSize().width  - 1);
		}
		int y = source.getY() + source.getSize().height;
		if (y > getSize().getHeight())
		{
			y = (int) (source.getY() - keyb.getSize().height - 1);
		}
		keyb.setBounds(x, y, keyb.getSize().width, keyb.getSize().height);
		keyb.toFront();
		keyb.setVisible(true);

		source.selectAll();
		
	}

	@Override
	public void focusLost(FocusEvent e) {
		NumericField.commit((JTextField)e.getSource());
		if (keyb != null)
		{
			keyb.setVisible(true);
			keyb.dispose();
		}
	}
}
