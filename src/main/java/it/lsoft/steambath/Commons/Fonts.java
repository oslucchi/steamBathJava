package it.lsoft.steambath.Commons;

import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.io.InputStream;

import org.apache.log4j.Logger;

/** Makes the bundled Arsenal font available to new Font("Arsenal", ...). */
public class Fonts
{
	private static final Logger logger = Logger.getLogger(Fonts.class);

	private Fonts() { }

	public static void register()
	{
		for (String style : new String[] { "Regular", "Bold", "Italic" })
		{
			try (InputStream in = Fonts.class.getResourceAsStream("/fonts/Arsenal-" + style + ".ttf"))
			{
				GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(Font.createFont(Font.TRUETYPE_FONT, in));
			}
			catch (IOException | FontFormatException e)
			{
				// not fatal: Java falls back to its default font
				logger.error("Cannot load font Arsenal " + style, e);
			}
		}
	}
}
