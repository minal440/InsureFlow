package com.insureflow.model;

/**
 * Claim workflow, as in Guidewire ClaimCenter (simplified):
 *
 *   OPEN -> UNDER_REVIEW -> APPROVED -> PAID
 *     \          \
 *      +----------+-------> REJECTED
 *
 * Note: an enum cannot build an EnumSet of itself inside its own constructor
 * (the enum class is not initialised yet), so the rules live in a switch.
 */
public enum ClaimStatus {
    OPEN, UNDER_REVIEW, APPROVED, REJECTED, PAID;

    public boolean canMoveTo(ClaimStatus target) {
        return switch (this) {
            case OPEN -> target == UNDER_REVIEW || target == REJECTED;
            case UNDER_REVIEW -> target == APPROVED || target == REJECTED;
            case APPROVED -> target == PAID;
            case REJECTED, PAID -> false;   // final states
        };
    }
}
