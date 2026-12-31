package it.lsoft.steambath.Commons;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Map;
import java.util.TreeMap;

import org.apache.log4j.Logger;
import org.ini4j.Ini;
import org.ini4j.Wini;

/**
 * @author osvaldo
 *
 */
public class Parameters 
{
	static Logger logger = Logger.getLogger(Parameters.class);
	static public final int RED = 0;
	static public final int GREEN = 1;
	static public final int BLUE = 2;
	static public final int MIN = 0;
	static public final int MAX = 1;
	static public final int SPEED = 2;
	static public final int ACT = 3;
	static public final int TMR_BYTE_0 = 0;
	static public final int TMR_BYTE_1 = 1;
	static public final int DAYS = 2;
	static public final int HOURS = 3;
	static public final int MINS = 4;
	static public final int SECS = 5;
	static public final int TENTH_OF_MILS = 6;
	static public final int FADETMR_AUTO = 0;
	static public final int FADETMR_MANUAL = 1;
	
	
	int[][] starry = new int[3][4];
	int[][] lights = new int[3][4];
	int[][] starryTimers = new int[3][7];
	int[][] lightsTimers = new int[3][7];
	int[] starryManual = new int[3];
	int[] lightsManual = new int[3];
	
	int humidity = 70;
	int temperature = 40;
	int timer = 30;
	
	int dimAfterSecs;
	double dimDotMm;
	double screenDiagonalInches;
	int statusSecs;
	private static final String NUMBER = "\\d{1,9}(\\.\\d{1,9})?";

	int[] lightsFadeTimer = new int[2];
	int[] lightsFadeLowerBound = new int[3];
	
	private static Parameters instance = null;
	private static String confFilePath = null;
	private Ini ini = null;
	
	public static Parameters getInstance(String pConfFilePath) //throws InvalidFileFormatException, IOException
	{
		confFilePath = pConfFilePath;
		if (instance == null)
			instance = new Parameters(confFilePath);
		return instance;
	}
	
	/** Settings live outside the jar: -Dsteambath.config=..., or ~/.steambath/config.txt */
	private static Path configFile()
	{
		String path = System.getProperty("steambath.config");
		return (path != null ? Path.of(path) : Path.of(System.getProperty("user.home"), ".steambath", "config.txt"))
				.toAbsolutePath();
	}

	/**
	 * Reads the settings. Whatever is missing or not a number is taken from the
	 * defaults in the jar, so a damaged file can never stop the application.
	 */
	private static Ini load() throws IOException
	{
		Ini defaults;
		try (InputStream in = Parameters.class.getResourceAsStream(confFilePath))
		{
			defaults = new Wini(in);
		}
		Path file = configFile();
		if (Files.notExists(file))
		{
			store(defaults);
			return defaults;
		}

		Ini settings;
		try (InputStream in = Files.newInputStream(file))
		{
			settings = new Wini(in);
		}
		catch (IOException e)
		{
			logger.error("Cannot read " + file, e);
			settings = new Wini();
		}
		int replaced = 0;
		boolean damaged = !settings.containsKey("starry");
		for (String section : defaults.keySet())
		{
			if (section.equals("radio") && settings.containsKey(section))
			{
				continue; // the user's own list of stations
			}
			for (String key : defaults.get(section).keySet())
			{
				String value = settings.get(section, key);
				boolean numeric = defaults.get(section, key).matches(NUMBER);
				if (value == null || numeric && !value.trim().matches(NUMBER))
				{
					settings.put(section, key, defaults.get(section, key));
					replaced++;
					damaged |= value != null; // merely missing: added by a newer version
				}
			}
		}
		if (replaced > 0)
		{
			if (damaged)
			{
				Path copy = file.resolveSibling(file.getFileName() + ".damaged");
				Files.copy(file, copy, StandardCopyOption.REPLACE_EXISTING);
				logger.warn(file + " was damaged, old file kept as " + copy);
			}
			logger.warn(replaced + " settings missing or invalid in " + file + ", defaults used");
			store(settings);
		}
		return settings;
	}

	/**
	 * Writes aside, forces the data to the SD card and only then renames: after a
	 * power cut there is either the old file or the new one. Without the force the
	 * new file can be left full of zeros.
	 */
	private static void store(Ini settings) throws IOException
	{
		Path file = configFile();
		Files.createDirectories(file.getParent());
		Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
		ByteArrayOutputStream content = new ByteArrayOutputStream();
		settings.store(content);
		try (FileChannel out = FileChannel.open(tmp, StandardOpenOption.CREATE, StandardOpenOption.WRITE,
				StandardOpenOption.TRUNCATE_EXISTING))
		{
			ByteBuffer data = ByteBuffer.wrap(content.toByteArray());
			while (data.hasRemaining())
			{
				out.write(data);
			}
			out.force(true);
		}
		Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		try (FileChannel dir = FileChannel.open(file.getParent(), StandardOpenOption.READ))
		{
			dir.force(true); // makes the rename itself permanent
		}
	}

	public Parameters rescan() throws IOException
	{
		instance = new Parameters(confFilePath);
		return instance;
	}

	private Parameters(String pConfFilePath) // throws InvalidFileFormatException, IOException
	{
	    // Inizializza la libreria di log
		// PropertyConfigurator.configure("/Watering.ini");
		
	    // Leggere i Parametri con cui gira questa istanza dell'applicazione
		try 
		{
			ini = load();
		}
		catch (IOException e) 
		{
			logger.fatal("Exception " + e.getMessage() + " on Params Ini. Aborting");
			System.exit(-1);
		}
		
		starry[RED][MIN] = Integer.parseInt(ini.get("starry", "redMin"));
		starry[RED][MAX] = Integer.parseInt(ini.get("starry", "redMax"));
		starry[RED][SPEED] = Integer.parseInt(ini.get("starry", "redSpeed"));
		starry[RED][ACT] = Integer.parseInt(ini.get("starry", "redAct"));
		starry[GREEN][MIN] = Integer.parseInt(ini.get("starry", "greenMin"));
		starry[GREEN][MAX] = Integer.parseInt(ini.get("starry", "greenMax"));
		starry[GREEN][SPEED] = Integer.parseInt(ini.get("starry", "greenSpeed"));
		starry[GREEN][ACT] = Integer.parseInt(ini.get("starry", "greenAct"));
		starry[BLUE][MIN] = Integer.parseInt(ini.get("starry", "blueMin"));
		starry[BLUE][MAX] = Integer.parseInt(ini.get("starry", "blueMax"));
		starry[BLUE][SPEED] = Integer.parseInt(ini.get("starry", "blueSpeed"));
		starry[BLUE][ACT] = Integer.parseInt(ini.get("starry", "blueAct"));
		starryTimers[RED][DAYS] = Integer.parseInt(ini.get("starry", "redTmrDays"));
		starryTimers[RED][HOURS] = Integer.parseInt(ini.get("starry", "redTmrHours"));
		starryTimers[RED][MINS] = Integer.parseInt(ini.get("starry", "redTmrMins"));
		starryTimers[RED][SECS] = Integer.parseInt(ini.get("starry", "redTmrSecs"));
		starryTimers[RED][TENTH_OF_MILS] = Integer.parseInt(ini.get("starry", "redTmrTenthMils"));
		starryTimers[GREEN][DAYS] = Integer.parseInt(ini.get("starry", "greenTmrDays"));
		starryTimers[GREEN][HOURS] = Integer.parseInt(ini.get("starry", "greenTmrHours"));
		starryTimers[GREEN][MINS] = Integer.parseInt(ini.get("starry", "greenTmrMins"));
		starryTimers[GREEN][SECS] = Integer.parseInt(ini.get("starry", "greenTmrSecs"));
		starryTimers[GREEN][TENTH_OF_MILS] = Integer.parseInt(ini.get("starry", "greenTmrTenthMils"));
		starryTimers[BLUE][DAYS] = Integer.parseInt(ini.get("starry", "blueTmrDays"));
		starryTimers[BLUE][HOURS] = Integer.parseInt(ini.get("starry", "blueTmrHours"));
		starryTimers[BLUE][MINS] = Integer.parseInt(ini.get("starry", "blueTmrMins"));
		starryTimers[BLUE][SECS] = Integer.parseInt(ini.get("starry", "blueTmrSecs"));
		starryTimers[BLUE][TENTH_OF_MILS] = Integer.parseInt(ini.get("starry", "blueTmrTenthMils"));

		lights[RED][MIN] = Integer.parseInt(ini.get("lights", "redMin"));
		lights[RED][MAX] = Integer.parseInt(ini.get("lights", "redMax"));
		lights[RED][SPEED] = Integer.parseInt(ini.get("lights", "redSpeed"));
		lights[RED][ACT] = Integer.parseInt(ini.get("lights", "redAct"));
		lights[GREEN][MIN] = Integer.parseInt(ini.get("lights", "greenMin"));
		lights[GREEN][MAX] = Integer.parseInt(ini.get("lights", "greenMax"));
		lights[GREEN][SPEED] = Integer.parseInt(ini.get("lights", "greenSpeed"));
		lights[GREEN][ACT] = Integer.parseInt(ini.get("lights", "greenAct"));
		lights[BLUE][MIN] = Integer.parseInt(ini.get("lights", "blueMin"));
		lights[BLUE][MAX] = Integer.parseInt(ini.get("lights", "blueMax"));
		lights[BLUE][SPEED] = Integer.parseInt(ini.get("lights", "blueSpeed"));
		lights[BLUE][ACT] = Integer.parseInt(ini.get("lights", "blueAct"));
		lightsTimers[RED][DAYS] = Integer.parseInt(ini.get("lights", "redTmrDays"));
		lightsTimers[RED][HOURS] = Integer.parseInt(ini.get("lights", "redTmrHours"));
		lightsTimers[RED][MINS] = Integer.parseInt(ini.get("lights", "redTmrMins"));
		lightsTimers[RED][SECS] = Integer.parseInt(ini.get("lights", "redTmrSecs"));
		lightsTimers[RED][TENTH_OF_MILS] = Integer.parseInt(ini.get("lights", "redTmrTenthMils"));
		lightsTimers[GREEN][DAYS] = Integer.parseInt(ini.get("lights", "greenTmrDays"));
		lightsTimers[GREEN][HOURS] = Integer.parseInt(ini.get("lights", "greenTmrHours"));
		lightsTimers[GREEN][MINS] = Integer.parseInt(ini.get("lights", "greenTmrMins"));
		lightsTimers[GREEN][SECS] = Integer.parseInt(ini.get("lights", "greenTmrSecs"));
		lightsTimers[GREEN][TENTH_OF_MILS] = Integer.parseInt(ini.get("lights", "greenTmrTenthMils"));
		lightsTimers[BLUE][DAYS] = Integer.parseInt(ini.get("lights", "blueTmrDays"));
		lightsTimers[BLUE][HOURS] = Integer.parseInt(ini.get("lights", "blueTmrHours"));
		lightsTimers[BLUE][MINS] = Integer.parseInt(ini.get("lights", "blueTmrMins"));
		lightsTimers[BLUE][SECS] = Integer.parseInt(ini.get("lights", "blueTmrSecs"));
		lightsTimers[BLUE][TENTH_OF_MILS] = Integer.parseInt(ini.get("lights", "blueTmrTenthMils"));
		
		starryManual[RED] = Integer.parseInt(ini.get("manual", "starryManRedVal"));
		starryManual[GREEN] = Integer.parseInt(ini.get("manual", "starryManGreenVal"));
		starryManual[BLUE] = Integer.parseInt(ini.get("manual", "starryManBlueVal"));
		lightsManual[RED] = Integer.parseInt(ini.get("manual", "lightsManRedVal"));
		lightsManual[GREEN] = Integer.parseInt(ini.get("manual", "lightsManGreenVal"));
		lightsManual[BLUE] = Integer.parseInt(ini.get("manual", "lightsManBlueVal"));
				

		setTimers();
		
		humidity = Integer.parseUnsignedInt(ini.get("steamGen", "humidity"));
		temperature = Integer.parseUnsignedInt(ini.get("steamGen", "temperature"));
		timer = Integer.parseUnsignedInt(ini.get("steamGen", "timer"));
		
		// optional section: older configuration files do not have it
		dimAfterSecs = Integer.parseInt(getOrDefault("screen", "dimAfterSecs", "300"));
		dimDotMm = Double.parseDouble(getOrDefault("screen", "dotDiameterMm", "8"));
		screenDiagonalInches = Double.parseDouble(getOrDefault("screen", "diagonalInches", "7"));
		statusSecs = Math.max(1, Integer.parseInt(getOrDefault("mini", "statusSecs", "30")));

		if ((lightsFadeTimer[0] = Integer.parseInt(ini.get("fade", "timerAuto"))) > 600)
		{
			lightsFadeTimer[0] = 600; 
		}
		if ((lightsFadeTimer[1] = Integer.parseInt(ini.get("fade", "timerManual"))) < 30)
		{
			lightsFadeTimer[1] = 30; 
		}
		lightsFadeLowerBound[RED] = Integer.parseInt(ini.get("fade", "minRedVal"));
		lightsFadeLowerBound[GREEN] = Integer.parseInt(ini.get("fade", "minGreenVal"));
		lightsFadeLowerBound[BLUE] = Integer.parseInt(ini.get("fade", "minBlueVal"));
	}

	private String getOrDefault(String section, String key, String defaultValue)
	{
		String value = ini.get(section, key);
		return value != null ? value : defaultValue;
	}

	/** Seconds without touches before the screen goes black, 0 = never */
	public int getDimAfterSecs() {
		return dimAfterSecs;
	}

	public double getDimDotMm() {
		return dimDotMm;
	}

	/** Like the other setters: kept in memory until save() */
	public void setHouseLight(int red, int green, int blue) {
		ini.put("houseLight", "red", red);
		ini.put("houseLight", "green", green);
		ini.put("houseLight", "blue", blue);
	}

	public void setScreen(int dimAfterSecs, double dotMm, double diagonalInches) {
		this.dimAfterSecs = dimAfterSecs;
		this.dimDotMm = dotMm;
		this.screenDiagonalInches = diagonalInches;
		ini.put("screen", "dimAfterSecs", dimAfterSecs);
		ini.put("screen", "dotDiameterMm", Stepper.format(dotMm));
		ini.put("screen", "diagonalInches", Stepper.format(diagonalInches));
	}

	public void setStatusSecs(int secs) {
		this.statusSecs = secs;
		ini.put("mini", "statusSecs", secs);
	}

	/** The white of the house light: lower a colour if the strip looks tinted */
	public int[] getHouseLight() {
		int[] rgb = new int[3];
		String[] keys = { "red", "green", "blue" };
		for (int i = 0; i < 3; i++)
		{
			rgb[i] = Math.clamp((int) Double.parseDouble(getOrDefault("houseLight", keys[i], "255")), 0, 255);
		}
		return rgb;
	}

	/** Every subfolder is something that can be chosen on the main screen */
	public Path getMusicFolder() {
		return Path.of(getOrDefault("music", "folder", "~/music").replaceFirst("^~", System.getProperty("user.home")));
	}

	public int getMusicVolume() {
		return (int) Double.parseDouble(getOrDefault("music", "volume", "50"));
	}

	/** Name of the folder or station last chosen */
	public String getMusicChoice() {
		return getOrDefault("music", "choice", "");
	}

	/** Name and address of each radio station, by name (ini4j does not keep the order) */
	public Map<String, String> getRadioStations() {
		return ini.containsKey("radio") ? new TreeMap<>(ini.get("radio")) : Map.of();
	}

	public void saveMusic(int volume, String choice)
	{
		ini.put("music", "volume", volume);
		ini.put("music", "choice", choice);
		try
		{
			store(ini);
		}
		catch (IOException e)
		{
			logger.error("Cannot save the music settings", e);
		}
	}

	/** Seconds between two checks of what the Mini is really doing */
	public int getStatusSecs() {
		return statusSecs;
	}

	public double getScreenDiagonalInches() {
		return screenDiagonalInches;
	}

	/**
	 * Packs each timer in the 2 bytes of the I2C protocol: 2 bits for the unit
	 * (0 seconds, 1 minutes, 2 hours, 3 days), 7 bits for the value (6 in the
	 * first byte, the lowest one on top of the second), 7 bits for the next smaller unit.
	 */
	public void setTimers()
	{
		if (starryTimers[RED][DAYS] != 0)
		{
			starryTimers[RED][TMR_BYTE_0] = (int) (3<<6);
			starryTimers[RED][TMR_BYTE_0] |= ((starryTimers[RED][DAYS] >> 1) & 0b00111111);
			starryTimers[RED][TMR_BYTE_1] = (int) ((starryTimers[RED][DAYS] & 0b00000001) << 7);
			starryTimers[RED][TMR_BYTE_1] |= (starryTimers[RED][HOURS] & 0b01111111);
		}
		else if (starryTimers[RED][HOURS] != 0)
		{
			starryTimers[RED][TMR_BYTE_0] = (int) (2<<6);
			starryTimers[RED][TMR_BYTE_0] |= ((starryTimers[RED][HOURS] >> 1) & 0b00111111);
			starryTimers[RED][TMR_BYTE_1] = (int) ((starryTimers[RED][HOURS] & 0b00000001) << 7);
			starryTimers[RED][TMR_BYTE_1] |= (starryTimers[RED][MINS] & 0b01111111);
		}
		else if (starryTimers[RED][MINS] != 0)
		{
			starryTimers[RED][TMR_BYTE_0] = (int) (1<<6);
			starryTimers[RED][TMR_BYTE_0] |= ((starryTimers[RED][MINS] >> 1) & 0b00111111);
			starryTimers[RED][TMR_BYTE_1] = (int) ((starryTimers[RED][MINS] & 0b00000001) << 7);
			starryTimers[RED][TMR_BYTE_1] |= (starryTimers[RED][SECS] & 0b01111111);
		}
		else
		{
			starryTimers[RED][TMR_BYTE_0] = (int) ((starryTimers[RED][SECS] >> 1) & 0b00111111);
			starryTimers[RED][TMR_BYTE_1] = (int) ((starryTimers[RED][SECS] & 0b00000001) << 7);
			starryTimers[RED][TMR_BYTE_1] |= (int) (starryTimers[RED][TENTH_OF_MILS] & 0b01111111);
		}

		if (starryTimers[GREEN][DAYS] != 0)
		{
			starryTimers[GREEN][TMR_BYTE_0] = (int) (3<<6);
			starryTimers[GREEN][TMR_BYTE_0] |= ((starryTimers[GREEN][DAYS] >> 1) & 0b00111111);
			starryTimers[GREEN][TMR_BYTE_1] = (int) ((starryTimers[GREEN][DAYS] & 0b00000001) << 7);
			starryTimers[GREEN][TMR_BYTE_1] |= (starryTimers[GREEN][HOURS] & 0b01111111);
		}
		else if (starryTimers[GREEN][HOURS] != 0)
		{
			starryTimers[GREEN][TMR_BYTE_0] = (int) (2<<6);
			starryTimers[GREEN][TMR_BYTE_0] |= ((starryTimers[GREEN][HOURS] >> 1) & 0b00111111);
			starryTimers[GREEN][TMR_BYTE_1] = (int) ((starryTimers[GREEN][HOURS] & 0b00000001) << 7);
			starryTimers[GREEN][TMR_BYTE_1] |= (starryTimers[GREEN][MINS] & 0b01111111);
		}
		else if (starryTimers[GREEN][MINS] != 0)
		{
			starryTimers[GREEN][TMR_BYTE_0] = (int) (1<<6);
			starryTimers[GREEN][TMR_BYTE_0] |= ((starryTimers[GREEN][MINS] >> 1) & 0b00111111);
			starryTimers[GREEN][TMR_BYTE_1] = (int) ((starryTimers[GREEN][MINS] & 0b00000001) << 7);
			starryTimers[GREEN][TMR_BYTE_1] |= (starryTimers[GREEN][SECS] & 0b01111111);
		}
		else
		{
			starryTimers[GREEN][TMR_BYTE_0] = (int) ((starryTimers[GREEN][SECS] >> 1) & 0b00111111);
			starryTimers[GREEN][TMR_BYTE_1] = (int) ((starryTimers[GREEN][SECS] & 0b00000001) << 7);
			starryTimers[GREEN][TMR_BYTE_1] |= (int) (starryTimers[GREEN][TENTH_OF_MILS] & 0b01111111);
		}

		if (starryTimers[BLUE][DAYS] != 0)
		{
			starryTimers[BLUE][TMR_BYTE_0] = (int) (3<<6);
			starryTimers[BLUE][TMR_BYTE_0] |= ((starryTimers[BLUE][DAYS] >> 1) & 0b00111111);
			starryTimers[BLUE][TMR_BYTE_1] = (int) ((starryTimers[BLUE][DAYS] & 0b00000001) << 7);
			starryTimers[BLUE][TMR_BYTE_1] |= (starryTimers[BLUE][HOURS] & 0b01111111);
		}
		else if (starryTimers[BLUE][HOURS] != 0)
		{
			starryTimers[BLUE][TMR_BYTE_0] = (int) (2<<6);
			starryTimers[BLUE][TMR_BYTE_0] |= ((starryTimers[BLUE][HOURS] >> 1) & 0b00111111);
			starryTimers[BLUE][TMR_BYTE_1] = (int) ((starryTimers[BLUE][HOURS] & 0b00000001) << 7);
			starryTimers[BLUE][TMR_BYTE_1] |= (starryTimers[BLUE][MINS] & 0b01111111);
		}
		else if (starryTimers[BLUE][MINS] != 0)
		{
			starryTimers[BLUE][TMR_BYTE_0] = (int) (1<<6);
			starryTimers[BLUE][TMR_BYTE_0] |= ((starryTimers[BLUE][MINS] >> 1) & 0b00111111);
			starryTimers[BLUE][TMR_BYTE_1] = (int) ((starryTimers[BLUE][MINS] & 0b00000001) << 7);
			starryTimers[BLUE][TMR_BYTE_1] |= (starryTimers[BLUE][SECS] & 0b01111111);
		}
		else
		{
			starryTimers[BLUE][TMR_BYTE_0] = (int) ((starryTimers[BLUE][SECS] >> 1) & 0b00111111);
			starryTimers[BLUE][TMR_BYTE_1] = (int) ((starryTimers[BLUE][SECS] & 0b00000001) << 7);
			starryTimers[BLUE][TMR_BYTE_1] |= (int) (starryTimers[BLUE][TENTH_OF_MILS] & 0b01111111);
		}

		if (lightsTimers[RED][DAYS] != 0)
		{
			lightsTimers[RED][TMR_BYTE_0] = (int) (3<<6);
			lightsTimers[RED][TMR_BYTE_0] |= ((lightsTimers[RED][DAYS] >> 1) & 0b00111111);
			lightsTimers[RED][TMR_BYTE_1] = (int) ((lightsTimers[RED][DAYS] & 0b00000001) << 7);
			lightsTimers[RED][TMR_BYTE_1] |= (lightsTimers[RED][HOURS] & 0b01111111);
		}
		else if (lightsTimers[RED][HOURS] != 0)
		{
			lightsTimers[RED][TMR_BYTE_0] = (int) (2<<6);
			lightsTimers[RED][TMR_BYTE_0] |= ((lightsTimers[RED][HOURS] >> 1) & 0b00111111);
			lightsTimers[RED][TMR_BYTE_1] = (int) ((lightsTimers[RED][HOURS] & 0b00000001) << 7);
			lightsTimers[RED][TMR_BYTE_1] |= (lightsTimers[RED][MINS] & 0b01111111);
		}
		else if (lightsTimers[RED][MINS] != 0)
		{
			lightsTimers[RED][TMR_BYTE_0] = (int) (1<<6);
			lightsTimers[RED][TMR_BYTE_0] |= ((lightsTimers[RED][MINS] >> 1) & 0b00111111);
			lightsTimers[RED][TMR_BYTE_1] = (int) ((lightsTimers[RED][MINS] & 0b00000001) << 7);
			lightsTimers[RED][TMR_BYTE_1] |= (lightsTimers[RED][SECS] & 0b01111111);
		}
		else
		{
			lightsTimers[RED][TMR_BYTE_0] = (int) ((lightsTimers[RED][SECS] >> 1) & 0b00111111);
			lightsTimers[RED][TMR_BYTE_1] = (int) ((lightsTimers[RED][SECS] & 0b00000001) << 7);
			lightsTimers[RED][TMR_BYTE_1] |= (int) (lightsTimers[RED][TENTH_OF_MILS] & 0b01111111);
		}

		if (lightsTimers[GREEN][DAYS] != 0)
		{
			lightsTimers[GREEN][TMR_BYTE_0] = (int) (3<<6);
			lightsTimers[GREEN][TMR_BYTE_0] |= ((lightsTimers[GREEN][DAYS] >> 1) & 0b00111111);
			lightsTimers[GREEN][TMR_BYTE_1] = (int) ((lightsTimers[GREEN][DAYS] & 0b00000001) << 7);
			lightsTimers[GREEN][TMR_BYTE_1] |= (lightsTimers[GREEN][HOURS] & 0b01111111);
		}
		else if (lightsTimers[GREEN][HOURS] != 0)
		{
			lightsTimers[GREEN][TMR_BYTE_0] = (int) (2<<6);
			lightsTimers[GREEN][TMR_BYTE_0] |= ((lightsTimers[GREEN][HOURS] >> 1) & 0b00111111);
			lightsTimers[GREEN][TMR_BYTE_1] = (int) ((lightsTimers[GREEN][HOURS] & 0b00000001) << 7);
			lightsTimers[GREEN][TMR_BYTE_1] |= (lightsTimers[GREEN][MINS] & 0b01111111);
		}
		else if (lightsTimers[GREEN][MINS] != 0)
		{
			lightsTimers[GREEN][TMR_BYTE_0] = (int) (1<<6);
			lightsTimers[GREEN][TMR_BYTE_0] |= ((lightsTimers[GREEN][MINS] >> 1) & 0b00111111);
			lightsTimers[GREEN][TMR_BYTE_1] = (int) ((lightsTimers[GREEN][MINS] & 0b00000001) << 7);
			lightsTimers[GREEN][TMR_BYTE_1] |= (lightsTimers[GREEN][SECS] & 0b01111111);
		}
		else
		{
			lightsTimers[GREEN][TMR_BYTE_0] = (int) ((lightsTimers[GREEN][SECS] >> 1) & 0b00111111);
			lightsTimers[GREEN][TMR_BYTE_1] = (int) ((lightsTimers[GREEN][SECS] & 0b00000001) << 7);
			lightsTimers[GREEN][TMR_BYTE_1] |= (int) (lightsTimers[GREEN][TENTH_OF_MILS] & 0b01111111);
		}

		if (lightsTimers[BLUE][DAYS] != 0)
		{
			lightsTimers[BLUE][TMR_BYTE_0] = (int) (3<<6);
			lightsTimers[BLUE][TMR_BYTE_0] |= ((lightsTimers[BLUE][DAYS] >> 1) & 0b00111111);
			lightsTimers[BLUE][TMR_BYTE_1] = (int) ((lightsTimers[BLUE][DAYS] & 0b00000001) << 7);
			lightsTimers[BLUE][TMR_BYTE_1] |= (lightsTimers[BLUE][HOURS] & 0b01111111);
		}
		else if (lightsTimers[BLUE][HOURS] != 0)
		{
			lightsTimers[BLUE][TMR_BYTE_0] = (int) (2<<6);
			lightsTimers[BLUE][TMR_BYTE_0] |= ((lightsTimers[BLUE][HOURS] >> 1) & 0b00111111);
			lightsTimers[BLUE][TMR_BYTE_1] = (int) ((lightsTimers[BLUE][HOURS] & 0b00000001) << 7);
			lightsTimers[BLUE][TMR_BYTE_1] |= (lightsTimers[BLUE][MINS] & 0b01111111);
		}
		else if (lightsTimers[BLUE][MINS] != 0)
		{
			lightsTimers[BLUE][TMR_BYTE_0] = (int) (1<<6);
			lightsTimers[BLUE][TMR_BYTE_0] |= ((lightsTimers[BLUE][MINS] >> 1) & 0b00111111);
			lightsTimers[BLUE][TMR_BYTE_1] = (int) ((lightsTimers[BLUE][MINS] & 0b00000001) << 7);
			lightsTimers[BLUE][TMR_BYTE_1] |= (lightsTimers[BLUE][SECS] & 0b01111111);
		}
		else
		{
			lightsTimers[BLUE][TMR_BYTE_0] = (int) ((lightsTimers[BLUE][SECS] >> 1) & 0b00111111);
			lightsTimers[BLUE][TMR_BYTE_1] = (int) ((lightsTimers[BLUE][SECS] & 0b00000001) << 7);
			lightsTimers[BLUE][TMR_BYTE_1] |= (int) (lightsTimers[BLUE][TENTH_OF_MILS] & 0b01111111);
		}
	}
	
	public int[][] getStarry() {
		return starry;
	}

	public void setStarry(int[][] starry) {
		this.starry = starry;
	}

	public void setStarryElement(int color, int type, int value)
	{
		this.starry[color][type] = (int) value;
	}
	
	public int[][] getLights() {
		return lights;
	}

	public int[][] getLightsTimers() {
		return lightsTimers;
	}

	public int[][] getStarryTimers() {
		return starryTimers;
	}
	
	public String[] getStarryTimersAsString()
	{
		String retVal[] = new String[3];
		retVal[RED] = new String();
		for(int i = 7; i >= 6; i--)
		{
			retVal[RED] += (((starryTimers[RED][TMR_BYTE_0] & (1 << i)) == 0) ? "0" : "1");
		}
		retVal[RED] += " ";
		for(int i = 5; i >= 0; i--)
		{
			retVal[RED] += (((starryTimers[RED][TMR_BYTE_0] & (1 << i)) == 0) ? "0" : "1");
		}
		retVal[RED] += (((starryTimers[RED][TMR_BYTE_1] & (1 << 7)) == 0) ? "0" : "1");
		retVal[RED] += " ";
		for(int i = 6; i >= 0; i--)
		{
			retVal[RED] += (((starryTimers[RED][TMR_BYTE_1] & (1 << i)) == 0) ? "0" : "1");
		}

		retVal[GREEN] = new String();
		for(int i = 7; i >= 6; i--)
		{
			retVal[GREEN] += (((starryTimers[GREEN][TMR_BYTE_0] & (1 << i)) == 0) ? "0" : "1");
		}
		retVal[GREEN] += " ";
		for(int i = 5; i >= 0; i--)
		{
			retVal[GREEN] += (((starryTimers[GREEN][TMR_BYTE_0] & (1 << i)) == 0) ? "0" : "1");
		}
		retVal[GREEN] += (((starryTimers[GREEN][TMR_BYTE_1] & (1 << 7)) == 0) ? "0" : "1");
		retVal[GREEN] += " ";
		for(int i = 6; i >= 0; i--)
		{
			retVal[GREEN] += (((starryTimers[GREEN][TMR_BYTE_1] & (1 << i)) == 0) ? "0" : "1");
		}

		retVal[BLUE] = new String();
		for(int i = 7; i >= 6; i--)
		{
			retVal[BLUE] += (((starryTimers[BLUE][TMR_BYTE_0] & (1 << i)) == 0) ? "0" : "1");
		}
		retVal[BLUE] += " ";
		for(int i = 5; i >= 0; i--)
		{
			retVal[BLUE] += (((starryTimers[BLUE][TMR_BYTE_0] & (1 << i)) == 0) ? "0" : "1");
		}
		retVal[BLUE] += (((starryTimers[BLUE][TMR_BYTE_1] & (1 << 7)) == 0) ? "0" : "1");
		retVal[BLUE] += " ";
		for(int i = 6; i >= 0; i--)
		{
			retVal[BLUE] += (((starryTimers[BLUE][TMR_BYTE_1] & (1 << i)) == 0) ? "0" : "1");
		}
		return retVal;
	}
	
	public void setLights(int[][] lights) {
		this.lights = lights;
	}

	public void setLightsElement(int color, int type, int value)
	{
		this.lights[color][type] = (int) value;
	}
	
	public int getHumidity() {
		return humidity;
	}

	public void setHumidity(int humidity) {
		this.humidity = humidity;
	}

	public int getTemperature() {
		return temperature;
	}

	public void setTemperature(int temperature) {
		this.temperature = temperature;
	}

	public int getTimer() {
		return timer;
	}

	public void setTimer(int timer) {
		this.timer = timer;
	}

	public void save()
	{
		ini.put("starry", "redMin", starry[RED][MIN]);
		ini.put("starry", "redMax", starry[RED][MAX]);
		ini.put("starry", "redSpeed", starry[RED][SPEED]);
		ini.put("starry", "greenMin", starry[GREEN][MIN]);
		ini.put("starry", "greenMax", starry[GREEN][MAX]);
		ini.put("starry", "greenSpeed", starry[GREEN][SPEED]);
		ini.put("starry", "blueMin", starry[BLUE][MIN]);
		ini.put("starry", "blueMax", starry[BLUE][MAX]);
		ini.put("starry", "blueSpeed", starry[BLUE][SPEED]);
		ini.put("starry", "redTmrHours", starryTimers[RED][HOURS]);
		ini.put("starry", "redTmrMins", starryTimers[RED][MINS]);
		ini.put("starry", "redTmrSecs", starryTimers[RED][SECS]);
		ini.put("starry", "redTmrTenthMils", starryTimers[RED][TENTH_OF_MILS]);
		ini.put("starry", "greenTmrHours", starryTimers[GREEN][HOURS]);
		ini.put("starry", "greenTmrMins", starryTimers[GREEN][MINS]);
		ini.put("starry", "greenTmrSecs", starryTimers[GREEN][SECS]);
		ini.put("starry", "greenTmrTenthMils", starryTimers[GREEN][TENTH_OF_MILS]);
		ini.put("starry", "blueTmrHours", starryTimers[BLUE][HOURS]);
		ini.put("starry", "blueTmrMins", starryTimers[BLUE][MINS]);
		ini.put("starry", "blueTmrSecs", starryTimers[BLUE][SECS]);
		ini.put("starry", "blueTmrTenthMils", starryTimers[BLUE][TENTH_OF_MILS]);

		ini.put("lights", "redMin", lights[RED][MIN]);
		ini.put("lights", "redMax", lights[RED][MAX]);
		ini.put("lights", "redSpeed", lights[RED][SPEED]);
		ini.put("lights", "greenMin", lights[GREEN][MIN]);
		ini.put("lights", "greenMax", lights[GREEN][MAX]);
		ini.put("lights", "greenSpeed", lights[GREEN][SPEED]);
		ini.put("lights", "blueMin", lights[BLUE][MIN]);
		ini.put("lights", "blueMax", lights[BLUE][MAX]);
		ini.put("lights", "blueSpeed", lights[BLUE][SPEED]);
		ini.put("lights", "redTmrHours", lightsTimers[RED][HOURS]);
		ini.put("lights", "redTmrMins", lightsTimers[RED][MINS]);
		ini.put("lights", "redTmrSecs", lightsTimers[RED][SECS]);
		ini.put("lights", "redTmrTenthMils", lightsTimers[RED][TENTH_OF_MILS]);
		ini.put("lights", "greenTmrHours", lightsTimers[GREEN][HOURS]);
		ini.put("lights", "greenTmrMins", lightsTimers[GREEN][MINS]);
		ini.put("lights", "greenTmrSecs", lightsTimers[GREEN][SECS]);
		ini.put("lights", "greenTmrTenthMils", lightsTimers[GREEN][TENTH_OF_MILS]);
		ini.put("lights", "blueTmrHours", lightsTimers[BLUE][HOURS]);
		ini.put("lights", "blueTmrMins", lightsTimers[BLUE][MINS]);
		ini.put("lights", "blueTmrSecs", lightsTimers[BLUE][SECS]);
		ini.put("lights", "blueTmrTenthMils", lightsTimers[BLUE][TENTH_OF_MILS]);

		ini.put("manual", "starryManRedVal", starryManual[RED]);
		ini.put("manual", "starryManGreenVal", starryManual[GREEN]);
		ini.put("manual", "starryManBlueVal", starryManual[BLUE]);
		ini.put("manual", "lightsManRedVal", lightsManual[RED]);
		ini.put("manual", "lightsManGreenVal", lightsManual[GREEN]);
		ini.put("manual", "lightsManBlueVal", lightsManual[BLUE]);

		setTimers();

		ini.put("steamGen", "humidity", humidity);
		ini.put("steamGen", "temperature", temperature);
		ini.put("steamGen", "timer", timer);
		
		ini.put("fade", "timerAuto", lightsFadeTimer[FADETMR_AUTO]);
		ini.put("fade", "timerManual", lightsFadeTimer[FADETMR_MANUAL]);
		
		ini.put("fade", "minRedVal", lightsFadeLowerBound[RED]);
		ini.put("fade", "minGreenVal", lightsFadeLowerBound[GREEN]);
		ini.put("fade", "minBlueVal", lightsFadeLowerBound[BLUE]);

		try 
		{
			store(ini);
		}
		catch (IOException e)
		{
			logger.error("Cannot save the configuration", e);
		}
	}

	public void setStarryTimers(int color, int item, String value) {
		this.starryTimers[color][item] = Byte.valueOf(value);
	}

	public void setLightsTimers(int color, int item, String value) {
		this.lightsTimers [color][item] = Byte.valueOf(value);
	}

	public int[] getStarryManual() {
		return starryManual;
	}

	public void setStarryManual(int[] starryManual) {
		this.starryManual = starryManual;
	}

	public void setStarryManual(int ledId, int value) {
		this.starryManual[ledId] = (int) value;
	}

	public int[] getLightsManual() {
		return lightsManual;
	}

	public void setLightsManual(int[] lightsManual) {
		this.lightsManual = lightsManual;
	}
	
	public void setLightsManual(int ledId, int value) {
		this.lightsManual[ledId] = (int) value;
	}

	public int[] getLightsFadeTimers() {
		return lightsFadeTimer;
	}
	
	public void setLightsFadeTimers(int selector, String value)
	{
		this.lightsFadeTimer[selector] = Integer.valueOf(value);
	}
	
	public int[] getLightsFadeLowerBound()
	{
		return lightsFadeLowerBound;
	}
	
	public void setLightsFadeLowerBound(int led, String value)
	{
		this.lightsFadeLowerBound[led] = Integer.valueOf(value);
	}
	
}
