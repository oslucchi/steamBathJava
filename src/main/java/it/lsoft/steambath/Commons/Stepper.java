package it.lsoft.steambath.Commons;

import java.awt.Color;
import java.awt.Font;
import java.awt.Insets;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.Timer;

/** A number changed with two large buttons; keeping one pressed goes on. */
public class Stepper extends JPanel
{
	private static final long serialVersionUID = 1L;

	private final double min, max, step;
	private final JLabel shown = new JLabel("", SwingConstants.CENTER);
	private double value;

	public Stepper(String text, double min, double max, double step)
	{
		this.min = min;
		this.max = max;
		this.step = step;
		setLayout(null);
		setBackground(Color.WHITE);
		setSize(528, 50);
		JLabel label = new JLabel(text);
		label.setFont(new Font("Arsenal", Font.PLAIN, 18));
		label.setForeground(Color.DARK_GRAY);
		label.setBounds(0, 0, 300, 48);
		add(label);
		button("\u2212", 304, -step);
		shown.setFont(new Font("Arsenal", Font.PLAIN, 20));
		shown.setBounds(364, 0, 104, 48);
		add(shown);
		button("+", 472, step);
	}

	private void button(String sign, int x, double change)
	{
		JButton b = new JButton(sign);
		b.setFont(new Font("Dialog", Font.PLAIN, 22));
		b.setForeground(Color.DARK_GRAY);
		b.setBackground(Color.WHITE);
		b.setMargin(new Insets(0, 0, 0, 0));
		b.setFocusable(false);
		b.setBounds(x, 0, 56, 48);
		Timer repeat = new Timer(120, e -> setValue(value + change));
		repeat.setInitialDelay(500);
		b.getModel().addChangeListener(e -> {
			boolean pressed = b.getModel().isPressed() && b.getModel().isArmed();
			if (pressed && !repeat.isRunning())
			{
				setValue(value + change);
				repeat.start();
			}
			else if (!pressed)
			{
				repeat.stop();
			}
		});
		add(b);
	}

	public double getValue()
	{
		return value;
	}

	public void setValue(double v)
	{
		value = Math.clamp(Math.round(v / 0.1) / 10.0, min, max);
		shown.setText(format(value));
	}

	/** Without decimals where there are none. */
	static String format(double v)
	{
		return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
	}
}
