/** Mirrors the shared Kotlin domain (features/scan/domain/.../ai/AiEngine.kt). */
export type AiTask = "DIAGNOSIS" | "LABEL" | "PLAN" | "PRIVACY" | "REPAIR_OR_REPLACE" | "SEASON";
export type AiMode = "PREFER_ON_DEVICE" | "ONLY_ON_DEVICE" | "PREFER_IN_CLOUD" | "ONLY_IN_CLOUD";
export type AiSource = "ON_DEVICE" | "CLOUD";
export type OnDeviceStatus = "AVAILABLE" | "DOWNLOADABLE" | "DOWNLOADING" | "UNAVAILABLE";

export interface AiImage {
  /** Base64 without the data: prefix. */
  base64: string;
  mimeType: "image/jpeg" | "image/png";
}

export interface AiRequest {
  task: AiTask;
  system: string;
  prompt: string;
  image?: AiImage;
  mode: AiMode;
  temperature: number;
}

export interface AiResult<T> {
  value: T;
  source: AiSource;
  latencyMs: number;
}

export class AiError extends Error {
  constructor(
    readonly kind: "ON_DEVICE_UNAVAILABLE" | "INVALID_RESPONSE" | "NOT_CONFIGURED" | "FAILURE",
    message: string,
  ) {
    super(message);
  }
}

export interface AiEngine {
  onDeviceStatus(): Promise<OnDeviceStatus>;
  /** Must be called after a user gesture (Chrome requirement). Progress is 0..1. */
  downloadOnDeviceModel(onProgress: (fraction: number) => void): Promise<void>;
  generate(request: AiRequest): Promise<AiResult<string>>;
}
