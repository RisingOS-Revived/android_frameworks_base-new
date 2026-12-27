/*
 * Copyright (C) 2026 The RisingOS_Revived Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.rising.scene.lockscreen

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.IntSize

/**
 * Lets the touches on this layout also reach the siblings it covers.
 *
 * Compose only sends a touch to the topmost sibling that was hit, unless that same layout shares
 * it. An AndroidView does share its touches, but not through a parent layout, so a layer that
 * covers the screen with one needs this.
 */
internal fun Modifier.sharePointerInputWithSiblings(): Modifier =
    this then SharePointerInputElement

private data object SharePointerInputElement : ModifierNodeElement<SharePointerInputNode>() {
    override fun create() = SharePointerInputNode()

    override fun update(node: SharePointerInputNode) {}

    override fun InspectorInfo.inspectableProperties() {
        name = "sharePointerInputWithSiblings"
    }
}

private class SharePointerInputNode : Modifier.Node(), PointerInputModifierNode {
    override fun sharePointerInputWithSiblings(): Boolean = true

    override fun onPointerEvent(
        pointerEvent: PointerEvent,
        pass: PointerEventPass,
        bounds: IntSize,
    ) {}

    override fun onCancelPointerInput() {}
}
