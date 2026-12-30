import "@testing-library/jest-dom/vitest";
import { afterEach } from "vitest";
import { clearApiCache } from "./api";

afterEach(() => clearApiCache());
