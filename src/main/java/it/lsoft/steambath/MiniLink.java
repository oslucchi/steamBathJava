package it.lsoft.steambath;

import java.awt.EventQueue;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import org.apache.log4j.Logger;

/**
 * Talks to the Mini in the background, one request at a time, so that the screen
 * never waits for it. Results are handed back on the Swing thread.
 */
public class MiniLink
{
	private static final Logger logger = Logger.getLogger(MiniLink.class);

	/** @return true if the Mini confirmed the command */
	public interface Command
	{
		boolean send() throws Exception;
	}

	public interface StatusListener
	{
		/** @param stripe @param starry real state; both null if the Mini did not answer */
		void status(LightStatus stripe, LightStatus starry);
	}

	private final I2CComm i2c;
	private final Runnable statusUnsupported;
	private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor(r -> {
		Thread t = new Thread(r, "mini-link");
		t.setDaemon(true);
		return t;
	});
	private ScheduledFuture<?> regularStatus;
	// used by the worker thread only
	private boolean statusSupported = true;
	private boolean lastStatusFailed = false;

	/** @param statusUnsupported told once, on the Swing thread, if the Mini answers but cannot report its status */
	public MiniLink(I2CComm i2c, Runnable statusUnsupported)
	{
		this.i2c = i2c;
		this.statusUnsupported = statusUnsupported;
	}

	/** Sends the commands in order, stopping at the first one that is not confirmed. */
	public void send(List<Command> commands, Consumer<Boolean> done)
	{
		worker.execute(() -> {
			boolean ok = true;
			try
			{
				for (Command c : commands)
				{
					if (!c.send())
					{
						ok = false;
						break;
					}
				}
			}
			catch (Exception e)
			{
				logger.error("Command failed", e);
				ok = false;
			}
			boolean result = ok;
			EventQueue.invokeLater(() -> done.accept(result));
		});
	}

	public void askStatus(StatusListener listener)
	{
		worker.execute(() -> readStatus(listener));
	}

	/** Asks now and then regularly, replacing any earlier rhythm. */
	public void askStatusEvery(int seconds, StatusListener listener)
	{
		if (regularStatus != null)
		{
			regularStatus.cancel(false);
		}
		regularStatus = worker.scheduleWithFixedDelay(() -> readStatus(listener), 0, seconds, TimeUnit.SECONDS);
	}

	private void readStatus(StatusListener listener)
	{
		if (!statusSupported)
		{
			return;
		}
		LightStatus stripe = null;
		LightStatus starry = null;
		try
		{
			LightStatus first = i2c.readStatus(I2CComm.CTRLID_RGBSTRIPE);
			if (first == null)
			{
				// Do not insist: with the old firmware every message may be the one that breaks the sync
				logger.warn("The firmware of the Mini cannot report its status, buttons rely on confirmations only");
				statusSupported = false;
				EventQueue.invokeLater(statusUnsupported);
				return;
			}
			starry = i2c.readStatus(I2CComm.CTRLID_STARRYSKY);
			stripe = starry == null ? null : first;
			lastStatusFailed = false;
		}
		catch (Exception e)
		{
			// also reached by a scheduled task, which would stop for good if it threw
			if (!lastStatusFailed)
			{
				logger.warn("Cannot read the status of the Mini, reported once until it works again: " + e.getMessage());
			}
			lastStatusFailed = true;
		}
		LightStatus a = stripe;
		LightStatus b = starry;
		EventQueue.invokeLater(() -> listener.status(a, b));
	}
}
