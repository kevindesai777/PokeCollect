// The on-device model, delivered by Google Play as an AI pack (Play for On-device AI).
//
// on-demand: Play downloads it only when the app asks (AiPackModelDelivery.request, the first time
// Ask opens), and unpacks it to internal storage where it has a real file path. People who only
// track cards never download the 584 MB. LiteRT-LM only opens a model by path, so an install-time
// pack (read through AssetManager) would have to be copied out and stored twice. Until 1.2 this was
// fast-follow, which downloaded it right after install whether Ask was ever used or not.
//
// The model file is never committed: run scripts/stage_model.sh before building a bundle.
plugins {
    alias(libs.plugins.androidAiPack)
}

aiPack {
    packName = "gemma_pack"
    dynamicDelivery {
        deliveryType = "on-demand"
    }
}
