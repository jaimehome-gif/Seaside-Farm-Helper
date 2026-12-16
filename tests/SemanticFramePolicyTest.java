package com.seaside.helper;

public final class SemanticFramePolicyTest {
    private static int checks;
    private static void check(boolean value,String why){
        checks++;
        if(!value)throw new AssertionError(why);
    }

    private static void normalSemanticTransition(){
        SemanticFramePolicy.Frame selected=SemanticFramePolicy.classify(true,false);
        check(SemanticFramePolicy.semanticAllowed(selected),
            "An OCR-verified frame can select a semantic control");
        SemanticFramePolicy.Frame independent=SemanticFramePolicy.classify(true,false);
        check(SemanticFramePolicy.activationAllowed(selected,independent),
            "Selection and independent pre-action OCR frames permit the semantic route");
        check(SemanticFramePolicy.outcome(independent,true)==SemanticFramePolicy.Outcome.STILL_PRESENT,
            "A still-present control is not a changed control");
        check(SemanticFramePolicy.outcome(independent,false)==SemanticFramePolicy.Outcome.CHANGED,
            "A complete permitted semantic scan can confirm control disappearance");
    }

    private static void ocrLossBeforeActivation(){
        SemanticFramePolicy.Frame selected=SemanticFramePolicy.classify(true,false);
        SemanticFramePolicy.Frame noText=SemanticFramePolicy.classify(true,true);
        check(SemanticFramePolicy.visualAllowed(noText),
            "A strong text-free farm remains eligible for separate visual checks");
        check(!SemanticFramePolicy.semanticAllowed(noText),
            "The same text-free frame cannot select a labelled control");
        check(!SemanticFramePolicy.activationAllowed(selected,noText),
            "OCR loss on the independent read blocks an already selected semantic click");
        check(SemanticFramePolicy.semanticAllowed(selected),
            "Selection evidence is retained separately from the changed current frame");
        check(!SemanticFramePolicy.activationAllowed(noText,selected),
            "Later OCR does not retrospectively authorize a text-free selection");
    }

    private static void ocrLossAfterActivation(){
        SemanticFramePolicy.Frame selected=SemanticFramePolicy.classify(true,false);
        SemanticFramePolicy.Frame beforeTap=SemanticFramePolicy.classify(true,false);
        check(SemanticFramePolicy.activationAllowed(selected,beforeTap),
            "The action was eligible before its outcome read lost OCR");
        SemanticFramePolicy.Frame afterTap=SemanticFramePolicy.classify(true,true);
        check(SemanticFramePolicy.outcome(afterTap,false)==SemanticFramePolicy.Outcome.UNVERIFIED,
            "Candidates erased by the visual-only gate cannot count as a changed control");
        check(SemanticFramePolicy.outcome(afterTap,true)==SemanticFramePolicy.Outcome.UNVERIFIED,
            "An Accessibility label alone cannot verify the result on a text-free frame");
        check(!SemanticFramePolicy.activationAllowed(selected,afterTap),
            "An unverified text-free result cannot authorize another semantic activation");
    }

    private static void unsafeScreenTransitions(){
        SemanticFramePolicy.Frame selected=SemanticFramePolicy.classify(true,false);
        for(boolean leftoverVisualFlag:new boolean[]{false,true}){
            SemanticFramePolicy.Frame unsafe=SemanticFramePolicy.classify(false,leftoverVisualFlag);
            check(unsafe==SemanticFramePolicy.Frame.BLOCKED,
                "A failed guard overrides either value of the visual-only flag");
            check(!SemanticFramePolicy.semanticAllowed(unsafe)&&!SemanticFramePolicy.visualAllowed(unsafe),
                "A blocked screen permits neither action route");
            check(!SemanticFramePolicy.activationAllowed(selected,unsafe),
                "A warning or failed read blocks a previously selected action");
            check(!SemanticFramePolicy.activationAllowed(unsafe,selected),
                "A later safe read cannot repair an invalid selection frame");
            check(SemanticFramePolicy.outcome(unsafe,false)==SemanticFramePolicy.Outcome.UNVERIFIED,
                "A blocked empty result cannot be counted as success");
            check(SemanticFramePolicy.outcome(unsafe,true)==SemanticFramePolicy.Outcome.UNVERIFIED,
                "A visible control on a blocked frame is not accepted result evidence");
        }
    }

    private static void completeTransitionMatrix(){
        SemanticFramePolicy.Frame[] frames={SemanticFramePolicy.Frame.BLOCKED,
            SemanticFramePolicy.Frame.OCR_VERIFIED,SemanticFramePolicy.Frame.VISUAL_ONLY};
        // Rows are the selection frame; columns are the independent pre-action frame.
        boolean[][] allowed={{false,false,false},{false,true,false},{false,false,false}};
        for(int selected=0;selected<frames.length;selected++)
            for(int current=0;current<frames.length;current++)
                check(SemanticFramePolicy.activationAllowed(frames[selected],frames[current])
                    ==allowed[selected][current],
                    "Semantic transition "+frames[selected]+" -> "+frames[current]);
        check(SemanticFramePolicy.visualAllowed(SemanticFramePolicy.Frame.OCR_VERIFIED),
            "The new policy retains OCR-verified visual-harvest eligibility");
    }

    private static void missingEvidence(){
        SemanticFramePolicy.Frame verified=SemanticFramePolicy.Frame.OCR_VERIFIED;
        check(!SemanticFramePolicy.semanticAllowed(null)&&!SemanticFramePolicy.visualAllowed(null),
            "Missing frame evidence cannot select either route");
        check(!SemanticFramePolicy.activationAllowed(null,verified),
            "No selection snapshot means no semantic activation");
        check(!SemanticFramePolicy.activationAllowed(verified,null),
            "No independent pre-action frame means no semantic activation");
        check(!SemanticFramePolicy.activationAllowed(null,null),
            "Two missing reads cannot authorize an action");
        check(SemanticFramePolicy.outcome(null,false)==SemanticFramePolicy.Outcome.UNVERIFIED,
            "Missing result evidence cannot turn an absent candidate into success");
        check(SemanticFramePolicy.outcome(null,true)==SemanticFramePolicy.Outcome.UNVERIFIED,
            "A previous label cannot replace missing result evidence");
    }

    public static void main(String[] args){
        normalSemanticTransition();
        ocrLossBeforeActivation();
        ocrLossAfterActivation();
        unsafeScreenTransitions();
        completeTransitionMatrix();
        missingEvidence();
        System.out.println(checks+" semantic frame-transition assertions passed");
    }
}
