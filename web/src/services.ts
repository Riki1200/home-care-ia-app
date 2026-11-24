import { WebAiEngine } from "./ai/webAiEngine";
import { HomeCareAi, StructuredAi } from "./domain/logics";
import { store } from "./store/store";

export const engine = new WebAiEngine();
export const homeCareAi = new HomeCareAi(new StructuredAi(engine, store.log), engine);
