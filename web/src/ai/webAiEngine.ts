import {
  getAI,
  getGenerativeModel,
  GoogleAIBackend,
  InferenceMode,
  InferenceSource,
  type GenerativeModel,
  type Part,
} from "firebase/ai";
import schemas from "../../../prompts/schemas.json";
import { getFirebaseApp } from "../firebase/app";
import { AiError, type AiEngine, type AiMode, type AiRequest, type AiResult, type AiTask, type OnDeviceStatus } from "./types";

/** Default cloud model (Gemini Developer API). */
export const DEFAULT_CLOUD_MODEL = import.meta.env.VITE_CLOUD_MODEL || "gemini-3.5-flash-lite";

const MODES: Record<AiMode, InferenceMode> = {
  PREFER_ON_DEVICE: InferenceMode.PREFER_ON_DEVICE,
  ONLY_ON_DEVICE: InferenceMode.ONLY_ON_DEVICE,
  PREFER_IN_CLOUD: InferenceMode.PREFER_IN_CLOUD,
  ONLY_IN_CLOUD: InferenceMode.ONLY_IN_CLOUD,
};

// Chrome Prompt API global (only present in supported Chrome builds).
declare global {
  // eslint-disable-next-line no-var
  var LanguageModel:
    | { availability(options?: object): Promise<"unavailable" | "downloadable" | "downloading" | "available"> }
    | undefined;
}

const EXPECTED_INPUTS = [{ type: "text" as const }, { type: "image" as const }];

/**
 * Firebase AI Logic hybrid engine for the web: Gemini Nano in Chrome (Prompt API) on-device,
 * Gemini in the cloud. Structured output uses the same JSON Schemas for both
 * (responseJsonSchema in the cloud, responseConstraint on-device).
 */
export class WebAiEngine implements AiEngine {
  private models = new Map<string, GenerativeModel>();

  constructor(private readonly cloudModel: () => string = () => DEFAULT_CLOUD_MODEL) {}

  private model(task: AiTask, mode: AiMode, temperature: number): GenerativeModel {
    const app = getFirebaseApp();
    if (!app) throw new AiError("NOT_CONFIGURED", "Firebase is not configured (see web/.env.example).");
    const key = `${task}|${mode}|${temperature}|${this.cloudModel()}`;
    let model = this.models.get(key);
    if (!model) {
      const schema = (schemas as unknown as Record<string, { [key: string]: unknown }>)[task];
      model = getGenerativeModel(getAI(app, { backend: new GoogleAIBackend() }), {
        mode: MODES[mode],
        inCloudParams: {
          model: this.cloudModel(),
          generationConfig: { temperature, responseMimeType: "application/json", responseJsonSchema: schema },
        },
        onDeviceParams: {
          createOptions: {
            expectedInputs: EXPECTED_INPUTS,
            expectedOutputs: [{ type: "text", languages: ["en"] }],
          },
          promptOptions: { responseConstraint: schema },
        },
      });
      this.models.set(key, model);
    }
    return model;
  }

  private statusCache: { value: OnDeviceStatus; at: number } | null = null;

  async onDeviceStatus(): Promise<OnDeviceStatus> {
    if (this.statusCache && Date.now() - this.statusCache.at < 15_000) return this.statusCache.value;
    const value = await this.readStatus();
    this.statusCache = { value, at: Date.now() };
    return value;
  }

  private async readStatus(): Promise<OnDeviceStatus> {
    try {
      const lm = globalThis.LanguageModel;
      if (!lm) return "UNAVAILABLE";
      // availability() can hang (e.g. headless Chrome); treat a slow answer as unavailable.
      const availability = await Promise.race([
        lm.availability({ expectedInputs: EXPECTED_INPUTS }),
        new Promise<"unavailable">((resolve) => setTimeout(() => resolve("unavailable"), 4000)),
      ]);
      return availability === "available"
        ? "AVAILABLE"
        : availability === "downloadable"
          ? "DOWNLOADABLE"
          : availability === "downloading"
            ? "DOWNLOADING"
            : "UNAVAILABLE";
    } catch {
      return "UNAVAILABLE";
    }
  }

  async downloadOnDeviceModel(onProgress: (fraction: number) => void): Promise<void> {
    await this.model("DIAGNOSIS", "PREFER_ON_DEVICE", 0.2).initializeDeviceModel(onProgress);
    this.statusCache = null;
  }

  async generate(request: AiRequest): Promise<AiResult<string>> {
    const status = await this.onDeviceStatus();
    if (request.mode === "ONLY_ON_DEVICE" && status !== "AVAILABLE") {
      throw new AiError("ON_DEVICE_UNAVAILABLE", "On-device model unavailable");
    }
    // If we already know Gemini Nano can't run, go straight to the cloud instead of letting the SDK
    // probe the Prompt API again (that probe can stall in some Chrome builds).
    const mode: AiMode = request.mode === "PREFER_ON_DEVICE" && status !== "AVAILABLE" ? "ONLY_IN_CLOUD" : request.mode;
    const model = this.model(request.task, mode, request.temperature);
    // Single-turn request; the system instruction is inlined so it also applies on-device.
    const parts: Array<string | Part> = [`${request.system}\n\n${request.prompt}`];
    if (request.image) {
      parts.push({ type: "inlineData", inlineData: { data: request.image.base64, mimeType: request.image.mimeType } });
    }
    const started = performance.now();
    let result;
    try {
      result = await model.generateContent(parts);
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      if (mode === "ONLY_ON_DEVICE") throw new AiError("ON_DEVICE_UNAVAILABLE", message);
      throw new AiError("FAILURE", message);
    }
    const latencyMs = Math.round(performance.now() - started);
    const source = result.response.inferenceSource
      ? result.response.inferenceSource === InferenceSource.ON_DEVICE
        ? "ON_DEVICE"
        : "CLOUD"
      : mode === "ONLY_ON_DEVICE"
        ? "ON_DEVICE"
        : "CLOUD";
    let text: string;
    try {
      text = result.response.text();
    } catch (e) {
      throw new AiError("INVALID_RESPONSE", e instanceof Error ? e.message : "Empty response");
    }
    return { value: text, source, latencyMs };
  }
}

/** Reads a picked file as a JPEG/PNG inline image (downscaled to keep tokens low). */
export async function fileToAiImage(file: File, maxSide = 1024): Promise<{ image: { base64: string; mimeType: "image/jpeg" }; previewUrl: string }> {
  const bitmap = await createImageBitmap(file);
  const scale = Math.min(1, maxSide / Math.max(bitmap.width, bitmap.height));
  const canvas = document.createElement("canvas");
  canvas.width = Math.round(bitmap.width * scale);
  canvas.height = Math.round(bitmap.height * scale);
  canvas.getContext("2d")!.drawImage(bitmap, 0, 0, canvas.width, canvas.height);
  const dataUrl = canvas.toDataURL("image/jpeg", 0.85);
  return { image: { base64: dataUrl.split(",")[1], mimeType: "image/jpeg" }, previewUrl: dataUrl };
}
