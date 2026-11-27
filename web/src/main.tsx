import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import "./index.css";
import App from "./App";
import { resumePendingWork } from "./store/session";

// Continue any AI request that was running when the page was closed or reloaded.
resumePendingWork();

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <App />
  </StrictMode>,
);
