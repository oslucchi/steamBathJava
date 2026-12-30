package it.lsoft.steambath;

/** What one of the Mini's light units is really doing. */
public record LightStatus(boolean on, boolean auto, boolean fading)
{
}
