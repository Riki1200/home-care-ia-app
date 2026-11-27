import { WebAiEngine } from "./ai/webAiEngine";
import { HomeCareAi, StructuredAi } from "./domain/logics";
import { aiConfig, initRemoteConfig } from "./firebase/remoteConfig";
import { store } from "./store/store";

initRemoteConfig();

export const engine = new WebAiEngine(aiConfig.cloudModelName);
export const homeCareAi = new HomeCareAi(new StructuredAi(engine, store.log, aiConfig), engine, aiConfig);
