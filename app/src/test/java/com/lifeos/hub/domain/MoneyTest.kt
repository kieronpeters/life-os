package com.lifeos.hub.domain

import com.google.common.truth.Truth.assertThat
import com.lifeos.hub.data.model.Money
import com.lifeos.hub.data.model.Percents
import org.junit.Test

class MoneyTest {

    @Test
    fun formatsEurosWithGroupingAndDecimals() {
        assertThat(Money.formatEur(2_486_032)).isEqualTo("€24,860.32")
        assertThat(Money.formatEur(124_890)).isEqualTo("€1,248.90")
        assertThat(Money.formatEur(200_000, withDecimals = false)).isEqualTo("€2,000")
        assertThat(Money.formatEur(751_10)).isEqualTo("€751.10")
    }

    @Test
    fun formatsSignedDeltas() {
        assertThat(Money.formatSigned(56_720)).isEqualTo("+€567.20")
        assertThat(Money.formatSigned(-1_200)).isEqualTo("-€12.00")
        assertThat(Money.formatSigned(0)).isEqualTo("+€0.00")
    }

    @Test
    fun convertsEurosToCentsWithoutFloatDrift() {
        assertThat(Money.of(0.1)).isEqualTo(10L)
        assertThat(Money.of(0.2)).isEqualTo(20L)
        assertThat(Money.of(1_248.90)).isEqualTo(124_890L)
        assertThat(Money.of(0.1) + Money.of(0.2)).isEqualTo(30L)
    }

    @Test
    fun percentFormattingUsesTwoDecimalsByDefault() {
        assertThat(Percents.signed(0.0234)).isEqualTo("+2.34%")
        assertThat(Percents.signed(-0.0172)).isEqualTo("-1.72%")
        assertThat(Percents.format(0.5)).isEqualTo("50.00%")
    }

    @Test
    fun fractionOfTotalIsSafeWhenTotalIsZero() {
        assertThat(Percents.ofTotal(100, 0)).isEqualTo(0.0)
        assertThat(Percents.ofTotal(50, 200)).isEqualTo(0.25)
    }
}
