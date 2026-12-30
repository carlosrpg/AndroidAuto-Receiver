package com.andrerinas.openheadunit.secondscreen

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class J7ClusterPolicyTest {
    @Test fun `display 2 is the J7 cluster display`() {
        assertTrue(J7ClusterPolicy.shouldSwitch(2))
    }

    @Test fun `built-in and other displays do not trigger the cluster switch`() {
        assertFalse(J7ClusterPolicy.shouldSwitch(0))
        assertFalse(J7ClusterPolicy.shouldSwitch(1))
        assertFalse(J7ClusterPolicy.shouldSwitch(3))
    }
}
