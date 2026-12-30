package it.lsoft.steambath.Commons;

import javax.swing.JTextField;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;

/** Restricts a text field to whole numbers within a range. */
public class NumericField
{
	private static final String RANGE = "numericField.range";
	private static final String LAST_VALID = "numericField.lastValid";

	private NumericField() { }

	/** Accepts only digits from now on; the range is applied by {@link #commit}. */
	public static void limit(JTextField field, int min, int max)
	{
		field.putClientProperty(RANGE, new int[] { min, max });
		int maxDigits = String.valueOf(max).length();
		((AbstractDocument) field.getDocument()).setDocumentFilter(new DocumentFilter()
		{
			@Override
			public void insertString(FilterBypass fb, int offset, String text, AttributeSet attr)
					throws BadLocationException
			{
				replace(fb, offset, 0, text, attr);
			}

			@Override
			public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attrs)
					throws BadLocationException
			{
				String s = text == null ? "" : text;
				if (s.chars().allMatch(c -> c >= '0' && c <= '9')
						&& fb.getDocument().getLength() - length + s.length() <= maxDigits)
				{
					fb.replace(offset, length, s, attrs);
				}
			}
		});
		commit(field);
	}

	/**
	 * Makes the content valid and returns it: an empty field gets its previous
	 * value back, a number out of range becomes the nearest allowed one.
	 */
	public static int commit(JTextField field)
	{
		int[] range = (int[]) field.getClientProperty(RANGE);
		Object lastValid = field.getClientProperty(LAST_VALID);
		String text = field.getText().trim();
		int value = !text.isEmpty() ? Integer.parseInt(text) : lastValid != null ? (Integer) lastValid : range[0];
		value = Math.clamp(value, range[0], range[1]);
		field.putClientProperty(LAST_VALID, value);
		if (!text.equals(String.valueOf(value)))
		{
			field.setText(String.valueOf(value));
		}
		return value;
	}
}
