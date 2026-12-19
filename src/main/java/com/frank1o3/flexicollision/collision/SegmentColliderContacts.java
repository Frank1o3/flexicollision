package com.frank1o3.flexicollision.collision;

import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SegmentColliderContacts {
	public record Contact(String segment, Vec3 point, Vec3 normal, double distance) {}

	private static final Map<UUID, Map<String, Contact>> CONTACTS = new ConcurrentHashMap<>();

	private SegmentColliderContacts() {}

	public static void record(UUID playerId, String segment, Vec3 point, Vec3 normal, double distance) {
		if (playerId == null || segment == null || !Double.isFinite(distance)) return;
		Contact contact = new Contact(segment,
			point == null ? Vec3.ZERO : point,
			normal == null ? Vec3.ZERO : normal,
			distance);
		CONTACTS.computeIfAbsent(playerId, ignored -> new ConcurrentHashMap<>())
			.put(segment, contact);
	}

	public static Contact get(UUID playerId, String segment) {
		if (playerId == null || segment == null) return null;
		Map<String, Contact> player = CONTACTS.get(playerId);
		return player == null ? null : player.get(segment);
	}

	public static List<Contact> get(UUID playerId) {
		Map<String, Contact> player = playerId == null ? null : CONTACTS.get(playerId);
		return player == null ? List.of() : List.copyOf(player.values());
	}

	public static void clear(UUID playerId) {
		if (playerId != null) CONTACTS.remove(playerId);
	}

	public static void clear() { CONTACTS.clear(); }
}
