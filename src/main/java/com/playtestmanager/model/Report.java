package com.playtestmanager.model;

/**
 * Common part of everything a tester submits for a {@link Playtest}: author, status, submitted time.
 * Each report type is a subclass with its own fields. A bug report also says which {@link TestFeature}
 * it was found in, because its reward is paid from that feature's pot.
 *
 * <p>TODO (team): fields, JPA mapping (@Entity, @Id) and relationships.
 */
public abstract class Report {
}
