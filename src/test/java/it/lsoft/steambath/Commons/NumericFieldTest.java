package it.lsoft.steambath.Commons;

import static org.junit.jupiter.api.Assertions.*;

import javax.swing.JTextField;

import org.junit.jupiter.api.Test;

class NumericFieldTest
{
	private static JTextField field(String text, int min, int max)
	{
		JTextField f = new JTextField(text);
		NumericField.limit(f, min, max);
		return f;
	}

	@Test
	void ignoresAnythingButDigitsAndTooManyOfThem()
	{
		JTextField f = field("12", 0, 255);
		f.replaceSelection("-");
		f.replaceSelection(".");
		assertEquals("12", f.getText());
		f.setText("1234");
		assertEquals("12", f.getText());
	}

	@Test
	void bringsNumbersIntoRange()
	{
		JTextField f = field("30", 30, 600);
		f.setText("999");
		assertEquals(600, NumericField.commit(f));
		assertEquals("600", f.getText());
		f.setText("5");
		assertEquals(30, NumericField.commit(f));
		f.setText("007");
		assertEquals(30, NumericField.commit(f));
	}

	@Test
	void emptyFieldGetsItsPreviousValueBack()
	{
		JTextField f = field("164", 0, 255);
		f.setText("");
		assertEquals(164, NumericField.commit(f));
		assertEquals("164", f.getText());
	}
}
