package it.lsoft.steambath.Commons;

import java.awt.AWTEvent;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.Random;

import javax.swing.JComponent;
import javax.swing.JRootPane;
import javax.swing.Timer;

/**
 * Blacks out the window when nobody touches it, leaving a small dark circle
 * wandering around to show that the system is on. The touch that wakes the
 * screen is swallowed, so it cannot press a button nobody could see.
 */
public class ScreenDimmer extends JComponent
{
	private static final long serialVersionUID = 1L;
	private static final Color DOT_COLOR = new Color(64, 64, 64);
	private static final int FRAME_MS = 50;
	private static final double PIXELS_PER_FRAME = 1.25; // 25 pixels per second
	private static final double MAX_TURN = 0.12; // radians per frame

	private int diameter;
	private final Timer idleTimer;
	private final Timer animation = new Timer(FRAME_MS, e -> moveDot());
	private final Random random = new Random();
	private boolean black = false;
	private double x, y, heading, turn;

	/** @param idleMs time without touches before the screen goes black; 0 disables dimming */
	public ScreenDimmer(JRootPane root, int idleMs, int diameter)
	{
		this.diameter = diameter;
		setOpaque(false);
		root.setGlassPane(this);
		setVisible(false);

		addMouseListener(new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				relight();
			}

			@Override
			public void mouseReleased(MouseEvent e)
			{
				// only now let touches through to the panels again
				if (!black)
				{
					setVisible(false);
				}
			}
		});

		idleTimer = new Timer(idleMs, e -> dim());
		idleTimer.setRepeats(false);
		Toolkit.getDefaultToolkit().addAWTEventListener(this::userActivity,
				AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_MOTION_EVENT_MASK | AWTEvent.KEY_EVENT_MASK);
		restartIdleTimer();
	}

	public void configure(int newIdleMs, int newDiameter)
	{
		diameter = newDiameter;
		idleTimer.setInitialDelay(newIdleMs);
		restartIdleTimer();
	}

	private void restartIdleTimer()
	{
		idleTimer.stop();
		if (idleTimer.getInitialDelay() > 0)
		{
			idleTimer.start();
		}
	}

	private void userActivity(AWTEvent e)
	{
		switch (e.getID())
		{
		case MouseEvent.MOUSE_PRESSED:
		case MouseEvent.MOUSE_RELEASED:
		case MouseEvent.MOUSE_DRAGGED:
		case KeyEvent.KEY_PRESSED:
			if (!black)
			{
				restartIdleTimer();
			}
			break;
		default:
			// enter/exit events are also generated when windows change, not by people
			break;
		}
	}

	public void dim()
	{
		// The keypad is a window of its own and would stay on top of the black screen
		KeyboardFocusManager.getCurrentKeyboardFocusManager().clearGlobalFocusOwner();
		for (Window w : Window.getWindows())
		{
			if (w instanceof VirtualKeyboard)
			{
				w.dispose();
			}
		}
		x = random.nextDouble() * Math.max(0, getParentWidth() - diameter);
		y = random.nextDouble() * Math.max(0, getParentHeight() - diameter);
		heading = random.nextDouble() * 2 * Math.PI;
		turn = 0;
		black = true;
		setCursor(noCursor());
		setOpaque(true);
		setVisible(true);
		repaint();
		animation.start();
	}

	/** Java has no "hidden" cursor: use an empty picture. */
	private static Cursor noCursor()
	{
		return Toolkit.getDefaultToolkit().createCustomCursor(
				new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB), new Point(0, 0), "none");
	}

	private void relight()
	{
		black = false;
		setCursor(null);
		animation.stop();
		setOpaque(false);
		getRootPane().repaint();
		restartIdleTimer();
	}

	public boolean isBlack()
	{
		return black;
	}

	double dotX()
	{
		return x;
	}

	double dotY()
	{
		return y;
	}

	private int getParentWidth()
	{
		return getRootPane().getWidth();
	}

	private int getParentHeight()
	{
		return getRootPane().getHeight();
	}

	/** One step along a slowly and randomly curving path, bouncing off the edges. */
	void moveDot()
	{
		repaintDot();
		turn = Math.clamp(turn + (random.nextDouble() - 0.5) * 0.02, -MAX_TURN / 2, MAX_TURN / 2);
		heading += turn;
		x += PIXELS_PER_FRAME * Math.cos(heading);
		y += PIXELS_PER_FRAME * Math.sin(heading);
		double maxX = Math.max(0, getParentWidth() - diameter);
		double maxY = Math.max(0, getParentHeight() - diameter);
		if (x < 0 || x > maxX)
		{
			x = Math.clamp(x, 0, maxX);
			heading = Math.PI - heading;
			turn = 0;
		}
		if (y < 0 || y > maxY)
		{
			y = Math.clamp(y, 0, maxY);
			heading = -heading;
			turn = 0;
		}
		repaintDot();
	}

	private void repaintDot()
	{
		repaint((int) x - 2, (int) y - 2, diameter + 4, diameter + 4);
	}

	@Override
	protected void paintComponent(Graphics g)
	{
		if (!black)
		{
			return;
		}
		g.setColor(Color.BLACK);
		g.fillRect(0, 0, getWidth(), getHeight());
		((Graphics2D) g).setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setColor(DOT_COLOR);
		g.fillOval((int) x, (int) y, diameter, diameter);
	}
}
