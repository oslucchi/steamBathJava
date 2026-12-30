package it.lsoft.steambath;

import java.io.IOException;

/** Raw byte access to the Arduino. Implementations must not alter the bytes. */
public interface I2CTransport
{
	void write(byte[] buffer, int offset, int length) throws IOException;

	/** @return the number of bytes read */
	int read(byte[] buffer, int offset, int length) throws IOException;
}
