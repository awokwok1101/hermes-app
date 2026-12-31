package com.m57.hermescontrol.data.ws

import com.m57.hermescontrol.data.ws.contract.RpcMethods
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Ratchet on typed RPC coverage (#1375 follow-up).
 *
 * The gateway contract publishes 275 methods; [RpcMethods.all] types 137 of them. Migrating a raw call site must
 * not delete typed descriptors, so the count may only move up. Raise [TYPED_METHOD_BASELINE] together with a new
 * descriptor — never lower it.
 *
 * Name membership and uniqueness are already guaranteed by [GatewayContractTest.typedParamsMatchTheContract]; this
 * guard exists solely to stop the typed surface from shrinking.
 */
class TypedRpcCoverageRatchetTest {
    @Test
    fun typedMethodCountOnlyMovesUp() {
        val typed = RpcMethods.all.size
        assertTrue(
            "RpcMethods.all shrank from $TYPED_METHOD_BASELINE to $typed typed methods. Restore the deleted " +
                "descriptor(s) instead of lowering TYPED_METHOD_BASELINE; raise it only when adding descriptors.",
            typed >= TYPED_METHOD_BASELINE,
        )
    }

    private companion object {
        /** `RpcMethods.all.size` on 2026-12-30. */
        const val TYPED_METHOD_BASELINE = 137
    }
}
