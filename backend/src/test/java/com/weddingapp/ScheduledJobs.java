package com.weddingapp;

import static org.mockito.Mockito.mock;

import java.util.List;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.config.ScheduledTask;
import org.springframework.scheduling.config.ScheduledTaskHolder;

/** The jobs that the application runs on a schedule. In tests each runs only when a test asks for it. */
@TestConfiguration(proxyBeanMethods = false)
public class ScheduledJobs {

	private final ScheduledTaskHolder jobs;

	ScheduledJobs(ScheduledTaskHolder jobs) {
		this.jobs = jobs;
	}

	/** Takes the place of the real one, and never starts anything. */
	@Bean
	static TaskScheduler taskScheduler() {
		return mock(TaskScheduler.class);
	}

	/** @param name part of the class and method, such as {@code EventRetries.retry}. Fails unless one job matches */
	public void run(String name) {
		List<ScheduledTask> found = jobs.getScheduledTasks().stream().filter(job -> job.toString().contains(name)).toList();
		if (found.size() != 1) {
			throw new AssertionError("Not exactly one job is called " + name + ": " + jobs.getScheduledTasks());
		}
		found.getFirst().getTask().getRunnable().run();
	}
}
