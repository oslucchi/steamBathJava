import java.awt.CardLayout;
import java.awt.EventQueue;

import javax.swing.JFrame;

import org.apache.log4j.Logger;

import it.lsoft.steambath.I2CComm;
import it.lsoft.steambath.I2CTransport;
import it.lsoft.steambath.Pi4jTransport;
import it.lsoft.steambath.SimulatedTransport;
import it.lsoft.steambath.SteamBathManager;
import it.lsoft.steambath.SteambathConfiguration;
import it.lsoft.steambath.Commons.Fonts;
import it.lsoft.steambath.Commons.Parameters;
import it.lsoft.steambath.Commons.ScreenDimmer;
import it.lsoft.steambath.Commons.Visualizer;

public class Steambath {
	private static final Logger logger = Logger.getLogger(Steambath.class);

	/**
	 * Launch the application. Use -Dsteambath.simulate=true to run without the Arduino.
	 */
	public static void main(String[] args) {
		EventQueue.invokeLater(() -> {
			try
			{
				start();
			}
			catch (Exception e)
			{
				logger.fatal("Startup failed", e);
				System.exit(1);
			}
		});
	}

	private static void start() throws Exception
	{
		Fonts.register();
		I2CTransport transport = Boolean.getBoolean("steambath.simulate")
				? new SimulatedTransport()
				: new Pi4jTransport(I2CComm.I2C_LIGHTS_AND_STEAM);
		SteambathConfiguration conf = new SteambathConfiguration();
		SteamBathManager sm = new SteamBathManager(new I2CComm(transport));

		Visualizer v = new Visualizer(conf, null, sm);
		conf.setVisualizer(v);
		sm.setVisualizer(v);

		JFrame container = new JFrame();
		// CardLayout gives both panels the full window; Visualizer picks the visible one
		container.setLayout(new CardLayout());
		container.add(sm, "sm");
		container.add(conf, "conf");
		container.add(conf.getPage2(), "conf2");
		conf.getPage2().setVisible(false);
		v.visualize("sm");

		container.setUndecorated(true);
		container.setBounds(1, 1, 598, 1022);
		container.setResizable(false);
		container.setFocusable(false);
		container.setVisible(true);

		sm.startWatchingMini();

		Parameters parms = Parameters.getInstance("/conf/config.txt");
		ScreenDimmer dimmer = new ScreenDimmer(container.getRootPane(), parms.getDimAfterSecs() * 1000, dotPixels(parms));
		conf.onSaved(() -> {
			dimmer.configure(parms.getDimAfterSecs() * 1000, dotPixels(parms));
			sm.settingsChanged();
		});
	}

	private static int dotPixels(Parameters parms)
	{
		double pixelsPerMm = Math.hypot(600, 1024) / (parms.getScreenDiagonalInches() * 25.4);
		return (int) Math.round(parms.getDimDotMm() * pixelsPerMm);
	}
}
