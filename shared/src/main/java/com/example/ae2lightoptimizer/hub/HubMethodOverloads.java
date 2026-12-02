package com.example.ae2lightoptimizer.hub;

import java.lang.reflect.Method;

/** Pure-JDK overload tie-breaking helper shared across versions without referencing MC/AE2 types. */
public final class HubMethodOverloads {
    private HubMethodOverloads() {}

    public static boolean shouldPreferRawAdd(Method addNeMember, Method addRawMember) {
        return addNeMember == null
                || (addRawMember != null
                && addNeMember.getDeclaringClass().isAssignableFrom(addRawMember.getDeclaringClass())
                && addNeMember.getDeclaringClass() != addRawMember.getDeclaringClass());
    }
}
