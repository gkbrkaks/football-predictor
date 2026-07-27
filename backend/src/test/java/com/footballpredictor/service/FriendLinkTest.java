package com.footballpredictor.service;

import com.footballpredictor.entity.FriendLink;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class FriendLinkTest {

    @Test
    void canonicalPair_ordersIdsAscending() {
        assertArrayEquals(new long[]{3, 7}, FriendLink.canonicalPair(7, 3));
        assertArrayEquals(new long[]{3, 7}, FriendLink.canonicalPair(3, 7));
    }

    @Test
    void canonicalPair_sameUserStillReturnsOrderedPair() {
        long[] pair = FriendLink.canonicalPair(5, 5);
        assertEquals(5, pair[0]);
        assertEquals(5, pair[1]);
    }
}
