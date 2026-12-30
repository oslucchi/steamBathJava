package it.lsoft.steambath.Commons;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.event.MouseEvent;

import javax.swing.JRootPane;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

class ScreenDimmerTest
{
	private static void mouse(ScreenDimmer d, int id)
	{
		d.dispatchEvent(new MouseEvent(d, id, System.currentTimeMillis(), 0, 10, 10, 1, false, MouseEvent.BUTTON1));
	}

	@Test
	void dotStaysOnScreenAndTheWakingTouchIsSwallowed() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			JRootPane root = new JRootPane();
			root.setSize(598, 1022);
			ScreenDimmer d = new ScreenDimmer(root, 0, 53);
			assertFalse(d.isVisible());

			d.dim();
			assertTrue(d.isBlack());
			double minX = 1e9, maxX = 0, minY = 1e9, maxY = 0;
			for (int i = 0; i < 200_000; i++)
			{
				d.moveDot();
				minX = Math.min(minX, d.dotX());
				maxX = Math.max(maxX, d.dotX());
				minY = Math.min(minY, d.dotY());
				maxY = Math.max(maxY, d.dotY());
			}
			assertTrue(minX >= 0 && maxX <= 598 - 53 && minY >= 0 && maxY <= 1022 - 53);
			assertTrue(maxX - minX > 300 && maxY - minY > 500, "the dot should roam the whole screen");

			mouse(d, MouseEvent.MOUSE_PRESSED);
			assertFalse(d.isBlack());
			assertTrue(d.isVisible(), "must keep swallowing the touch until it is released");
			mouse(d, MouseEvent.MOUSE_RELEASED);
			assertFalse(d.isVisible());
		});
	}
}
