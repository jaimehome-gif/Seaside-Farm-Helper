package com.seaside.helper;

/**
 * Keeps the text-free visual exception separate from semantic control evidence.
 * A permitted image-only farm can be used by the guarded visual harvest route,
 * but cannot select, activate or confirm the disappearance of a labelled control.
 *
 * These decisions cover only the type of frame evidence. The caller still checks
 * foreground, freshness, screen kind, exact control identity and session limits.
 */
final class SemanticFramePolicy {
    enum Frame { BLOCKED, OCR_VERIFIED, VISUAL_ONLY }
    enum Outcome { CHANGED, STILL_PRESENT, UNVERIFIED }

    private SemanticFramePolicy(){}

    /** A stale visual-only flag must never override a failed screen guard. */
    static Frame classify(boolean screenSafe,boolean textFreeVisualOnly){
        if(!screenSafe)return Frame.BLOCKED;
        return textFreeVisualOnly?Frame.VISUAL_ONLY:Frame.OCR_VERIFIED;
    }

    static boolean semanticAllowed(Frame frame){
        return frame==Frame.OCR_VERIFIED;
    }

    /** Eligibility for further visual checks; this alone cannot authorize a tap. */
    static boolean visualAllowed(Frame frame){
        return frame==Frame.OCR_VERIFIED||frame==Frame.VISUAL_ONLY;
    }

    /** The selection frame cannot be replaced by the later frame's permission. */
    static boolean activationAllowed(Frame selected,Frame current){
        return semanticAllowed(selected)&&semanticAllowed(current);
    }

    /**
     * Call only after a complete control-tree scan. An empty list on a blocked or
     * image-only frame says nothing about whether the previous control changed.
     * CHANGED means the control disappeared, never that inventory increased.
     */
    static Outcome outcome(Frame current,boolean previousControlPresent){
        if(!semanticAllowed(current))return Outcome.UNVERIFIED;
        return previousControlPresent?Outcome.STILL_PRESENT:Outcome.CHANGED;
    }
}
