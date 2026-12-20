/*
 * Copyright (C) 2026 H7Night <h7night@gmail.com>
 * This file is part of Kenko (GPL-3.0-or-later).
 */

package com.h7night.tore.domain.model

/**
 * Whether a just-ended training session is worth keeping.
 *
 * A session with no sets and under 60 seconds is treated as an accidental tap and discarded.
 */
fun shouldKeepSession(setCount: Int, elapsedSeconds: Long): Boolean =
    setCount > 0 || elapsedSeconds >= 60
