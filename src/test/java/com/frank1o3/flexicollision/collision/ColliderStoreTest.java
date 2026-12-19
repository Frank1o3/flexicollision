package com.frank1o3.flexicollision.collision;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ColliderStoreTest {
    @BeforeEach
    void clearStores() {
        DeformableColliderStore.clear();
        SupplementalColliderStore.clear();
        PlayerPartPoseStore.clear();
        SegmentedColliderStore.clear();
    }

    @Test
    void deformableColliderStoreUsesDefensiveCopies() {
        UUID playerId = UUID.randomUUID();
        float[] left = {0.0f, 1.0f, 0.0f, 0.1f, 1.1f, 0.1f,
                0.2f, 1.2f, 0.2f, 0.3f, 1.3f, 0.3f};
        float[] right = new float[0];

        DeformableColliderStore.update(playerId, left, right);
        left[0] = 1.5f;

        DeformableColliderStore.MeshPair stored = DeformableColliderStore.get(playerId);
        assertNotNull(stored);
        assertEquals(0.0f, stored.left()[0]);
        stored.left()[0] = 1.5f;
        assertEquals(0.0f, DeformableColliderStore.get(playerId).left()[0]);
    }

    @Test
    void deformableColliderStoreRejectsInvalidVertices() {
        assertFalse(DeformableColliderStore.valid(null));
        assertFalse(DeformableColliderStore.valid(new float[]{0.0f, 1.0f, 0.0f}));
        assertFalse(DeformableColliderStore.valid(new float[]{Float.NaN, 1.0f, 0.0f,
                0.1f, 1.1f, 0.1f, 0.2f, 1.2f, 0.2f, 0.3f, 1.3f, 0.3f}));
        assertTrue(DeformableColliderStore.valid(new float[0]));
    }

    @Test
    void supplementalColliderStoreUsesDefensiveCopies() {
        UUID playerId = UUID.randomUUID();
        float[] boxes = new float[SupplementalColliderStore.BODY_BOX_COUNT
                * SupplementalColliderStore.COMPONENTS_PER_BOX];
        for (int offset = 0; offset < boxes.length; offset += 6) {
            boxes[offset] = -0.25f;
            boxes[offset + 1] = 0.0f;
            boxes[offset + 2] = -0.25f;
            boxes[offset + 3] = 0.25f;
            boxes[offset + 4] = 1.8f;
            boxes[offset + 5] = 0.25f;
        }

        SupplementalColliderStore.update(playerId, boxes);
        boxes[0] = -1.0f;

        float[] stored = SupplementalColliderStore.get(playerId);
        assertNotNull(stored);
        assertEquals(-0.25f, stored[0]);
        stored[0] = -0.9f;
        assertEquals(-0.25f, SupplementalColliderStore.get(playerId)[0]);
    }

    @Test
    void partialPlayerPosePreservesOtherParts() {
        UUID playerId = UUID.randomUUID();
        float[] first = new float[PlayerPartPoseStore.PART_VALUES];
        float[] second = new float[PlayerPartPoseStore.PART_VALUES];
        for (int i = 0; i < first.length; i += 3) {
            first[i] = -0.1f;
            first[i + 1] = 0.5f;
            first[i + 2] = -0.1f;
            second[i] = 0.1f;
            second[i + 1] = 0.6f;
            second[i + 2] = 0.1f;
        }

        PlayerPartPoseStore.updatePart(playerId, 0, first);
        PlayerPartPoseStore.updatePart(playerId, 1, second);

        assertEquals(2, PlayerPartPoseStore.capturedPartCount(playerId));
        assertEquals(-0.1f, PlayerPartPoseStore.getPart(playerId, 0)[0]);
        assertEquals(0.1f, PlayerPartPoseStore.getPart(playerId, 1)[0]);
    }

    @Test
    void partialPlayerPoseRejectsInvalidMaskAndPart() {
        UUID playerId = UUID.randomUUID();
        float[] pose = new float[PlayerPartPoseStore.VALUES];

        assertFalse(PlayerPartPoseStore.validPartial(pose, 0));
        assertFalse(PlayerPartPoseStore.validPartial(pose, 1 << PlayerPartPoseStore.PART_COUNT));
        assertFalse(PlayerPartPoseStore.validPartial(null, 1));
        assertNull(PlayerPartPoseStore.getPart(playerId, -1));
        assertNull(PlayerPartPoseStore.getPart(playerId, PlayerPartPoseStore.PART_COUNT));
    }

    @Test
    void segmentedPlayerStoresEightLimbVolumes() {
        UUID playerId = UUID.randomUUID();
        float[] vertices = { -0.1f, 0.0f, -0.1f, 0.1f, 0.0f, -0.1f,
                0.1f, 0.8f, 0.1f, -0.1f, 0.8f, 0.1f };
        for (SegmentedColliderStore.LimbSegment segment :
                SegmentedColliderStore.LimbSegment.values()) {
            SegmentedColliderStore.update(playerId, segment, vertices);
        }
        assertEquals(8, SegmentedColliderStore.count(playerId));
        SegmentedColliderStore.remove(playerId);
        assertEquals(0, SegmentedColliderStore.count(playerId));
    }

    @Test
    void segmentContactStoreCanReachFootIK() {
        UUID playerId = UUID.randomUUID();
        SegmentColliderContacts.record(playerId, "LEFT_LOWER_LEG",
                net.minecraft.world.phys.Vec3.ZERO,
                new net.minecraft.world.phys.Vec3(0, 1, 0), 0.05);
        SegmentColliderContacts.Contact contact =
                SegmentColliderContacts.get(playerId, "LEFT_LOWER_LEG");
        assertNotNull(contact);
        assertEquals("LEFT_LOWER_LEG", contact.segment());
        assertEquals(0.05, contact.distance());
    }
}
