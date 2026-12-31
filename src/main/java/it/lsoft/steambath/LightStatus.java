package it.lsoft.steambath;

/** What one of the Mini's light units is really doing; the colours are the values of this moment, 0-255. */
public record LightStatus(boolean on, boolean auto, boolean fading, int red, int green, int blue)
{
	/** Steadily lit with exactly this colour. */
	public boolean shows(int[] rgb)
	{
		return on && !auto && !fading && red == rgb[0] && green == rgb[1] && blue == rgb[2];
	}
}
