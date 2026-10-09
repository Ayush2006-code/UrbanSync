package com.urbansync.util;

import java.util.Map;

/**
 * Implemented by objects that define their own public JSON representation.
 *
 * <p>Serialisation is explicit rather than reflective so that sensitive fields
 * (for example a user's password hash) can never leak into an API response by accident.</p>
 */
public interface JsonSerializable {

    /** Returns the fields to expose, in display order. Values must themselves be JSON-serialisable. */
    Map<String, Object> toJson();
}
