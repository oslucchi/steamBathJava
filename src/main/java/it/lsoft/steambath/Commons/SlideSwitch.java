package it.lsoft.steambath.Commons;

import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Consumer;

import javax.swing.JComponent;

/** A large on/off switch: slide the knob, or just tap it. */
public class SlideSwitch extends JComponent
{
	private static final long serialVersionUID = 1L;
	private static final int DRAG = 15; // pixels before a touch counts as sliding
	private static final Color OFF = new Color(224, 224, 224), ON = new Color(255, 214, 102), EDGE = new Color(122, 138, 153);

	private final String text;
	private boolean on = false;
	private int pressedAt = -1, draggedTo;

	/** @param wanted called with the position the user has chosen; the switch moves only through setOn() */
	public SlideSwitch(String text, Consumer<Boolean> wanted)
	{
		this.text = text;
		MouseAdapter finger = new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				if (isEnabled())
				{
					pressedAt = draggedTo = e.getX();
				}
			}

			@Override
			public void mouseDragged(MouseEvent e)
			{
				draggedTo = e.getX();
				repaint();
			}

			@Override
			public void mouseReleased(MouseEvent e)
			{
				if (pressedAt < 0)
				{
					return;
				}
				int moved = e.getX() - pressedAt;
				boolean target = Math.abs(moved) < DRAG ? !on : moved > 0;
				pressedAt = -1;
				repaint();
				if (isEnabled() && target != on)
				{
					wanted.accept(target);
				}
			}
		};
		addMouseListener(finger);
		addMouseMotionListener(finger);
	}

	public boolean isOn()
	{
		return on;
	}

	public void setOn(boolean on)
	{
		this.on = on;
		repaint();
	}

	@Override
	protected void paintComponent(Graphics g)
	{
		Graphics2D g2 = (Graphics2D) g.create();
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		int w = getWidth() - 1, h = getHeight() - 1, knob = h - 12, range = w - knob - 12;
		int x = on ? range : 0;
		if (pressedAt >= 0 && Math.abs(draggedTo - pressedAt) >= DRAG)
		{
			x = Math.clamp(x + draggedTo - pressedAt, 0, range);
		}
		g2.setColor(on ? ON : OFF);
		g2.fillRoundRect(0, 0, w, h, h, h);
		g2.setColor(EDGE);
		g2.drawRoundRect(0, 0, w, h, h, h);
		g2.setColor(isEnabled() ? Color.WHITE : OFF);
		g2.fillOval(6 + x, 6, knob, knob);
		g2.setColor(EDGE);
		g2.drawOval(6 + x, 6, knob, knob);
		g2.setColor(isEnabled() ? Color.DARK_GRAY : Color.GRAY);
		g2.setFont(getFont());
		FontMetrics fm = g2.getFontMetrics();
		g2.drawString(text, (w - fm.stringWidth(text)) / 2, (h + fm.getAscent() - fm.getDescent()) / 2);
		g2.dispose();
	}
}
