package com.ninetyduel.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LevelCurveTest {

    @Test
    void levelsFollowTheCurveAndStopAt100() {
        assertThat(GamificationService.levelFor(0)).isEqualTo(1);
        assertThat(GamificationService.levelFor(9)).isEqualTo(1);
        assertThat(GamificationService.levelFor(10)).isEqualTo(2);
        assertThat(GamificationService.levelFor(809)).isEqualTo(9);
        assertThat(GamificationService.levelFor(810)).isEqualTo(10);
        assertThat(GamificationService.levelFor(98_009)).isEqualTo(99);
        assertThat(GamificationService.levelFor(98_010)).isEqualTo(100);
        assertThat(GamificationService.levelFor(1_621_046)).isEqualTo(100);
        assertThat(GamificationService.xpForLevel(10)).isEqualTo(810);
        assertThat(GamificationService.xpForLevel(100)).isEqualTo(98_010);
    }

    @Test
    void wonCouponXpDependsOnMatchCountNotPoints() {
        assertThat(GamificationService.wonCouponXp(1)).isEqualTo(30);
        assertThat(GamificationService.wonCouponXp(5)).isEqualTo(70);
        assertThat(GamificationService.wonCouponXp(20)).isEqualTo(100);
    }
}
