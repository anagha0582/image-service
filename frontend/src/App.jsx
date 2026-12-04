import { useRef, useState } from "react";
import { uploadImage, transform, imageUrl, downloadImage } from "./api.js";

const fmtSize = (b) =>
  b > 1024 * 1024 ? (b / 1024 / 1024).toFixed(2) + " MB" : Math.max(1, Math.round(b / 1024)) + " KB";

export default function App() {
  // history = list of ImageResponse {id, filename, contentType, size}; last item is the current one
  const [history, setHistory] = useState([]);
  const [dims, setDims] = useState({ w: 0, h: 0 });
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [dragOver, setDragOver] = useState(false);
  const fileInput = useRef(null);
  const imageRef = useRef(null);
  const cropDrag = useRef(null);

  const [resize, setResize] = useState({ width: 400, height: 300 });
  const [resizeLocked, setResizeLocked] = useState(true);
  const [imageRatio, setImageRatio] = useState(1);
  const [crop, setCrop] = useState({ x: 0, y: 0, width: 200, height: 200 });
  const [text, setText] = useState("SAMPLE");
  const [compare, setCompare] = useState(false);

  const current = history[history.length - 1];

  async function run(fn) {
    setBusy(true);
    setError("");
    try {
      return await fn();
    } catch (e) {
      setError(e.message || "Something went wrong");
    } finally {
      setBusy(false);
    }
  }

  const handleFile = (file) => {
    if (!file) return;
    if (!file.type.startsWith("image/")) return setError("Please choose an image file.");
    if (file.size > 10 * 1024 * 1024) return setError("Max file size is 10 MB.");
    setCompare(false);
    setResizeLocked(true);
    run(async () => {
      const img = await uploadImage(file);
      setHistory([img]);
    });
  };

  const apply = (op, params) =>
    run(async () => {
      const img = await transform(current.id, op, params);
      setHistory((h) => [...h, img]);
    });

  const onImgLoad = (e) => {
    const { naturalWidth: w, naturalHeight: h } = e.target;
    setDims({ w, h });
    setResize({ width: w, height: h });
    setImageRatio(w / h);
    setCrop({
      x: Math.floor(w / 4),
      y: Math.floor(h / 4),
      width: Math.max(1, Math.floor(w / 2)),
      height: Math.max(1, Math.floor(h / 2)),
    });
  };

  const num = (setter, key) => (e) =>
    setter((s) => ({ ...s, [key]: e.target.value === "" ? "" : parseInt(e.target.value, 10) }));

  const resizeInput = (key) => (e) => {
    const value = e.target.value === "" ? "" : parseInt(e.target.value, 10);
    setResize((currentResize) => {
      const next = { ...currentResize, [key]: value };
      if (!resizeLocked || value === "" || !imageRatio) return next;

      if (key === "width") {
        next.height = Math.max(1, Math.round(value / imageRatio));
      } else {
        next.width = Math.max(1, Math.round(value * imageRatio));
      }
      return next;
    });
  };

  const getImagePoint = (event) => {
    const image = imageRef.current;
    if (!image || !dims.w || !dims.h) return null;

    const bounds = image.getBoundingClientRect();
    if (!bounds.width || !bounds.height) return null;
    const x = ((event.clientX - bounds.left) / bounds.width) * dims.w;
    const y = ((event.clientY - bounds.top) / bounds.height) * dims.h;
    return {
      x: Math.max(0, Math.min(dims.w, x)),
      y: Math.max(0, Math.min(dims.h, y)),
    };
  };

  const startCropSelection = (event) => {
    if (busy) return;
    const point = getImagePoint(event);
    if (!point) return;

    event.preventDefault();
    point.x = Math.min(point.x, dims.w - 1);
    point.y = Math.min(point.y, dims.h - 1);
    cropDrag.current = point;
    event.currentTarget.setPointerCapture(event.pointerId);
    setCrop({ x: Math.round(point.x), y: Math.round(point.y), width: 1, height: 1 });
  };

  const moveCropSelection = (event) => {
    if (!cropDrag.current) return;
    const point = getImagePoint(event);
    if (!point) return;

    const left = Math.round(Math.min(cropDrag.current.x, point.x));
    const top = Math.round(Math.min(cropDrag.current.y, point.y));
    const right = Math.round(Math.max(cropDrag.current.x, point.x));
    const bottom = Math.round(Math.max(cropDrag.current.y, point.y));
    const x = Math.min(dims.w - 1, left);
    const y = Math.min(dims.h - 1, top);
    setCrop({
      x,
      y,
      width: Math.max(1, Math.min(dims.w - x, right - x)),
      height: Math.max(1, Math.min(dims.h - y, bottom - y)),
    });
  };

  const finishCropSelection = () => {
    cropDrag.current = null;
  };

  const cropX = Math.max(0, Number(crop.x) || 0);
  const cropY = Math.max(0, Number(crop.y) || 0);
  const cropWidth = Math.max(0, Math.min(Number(crop.width) || 0, dims.w - cropX));
  const cropHeight = Math.max(0, Math.min(Number(crop.height) || 0, dims.h - cropY));
  const cropSelectionStyle =
    dims.w && dims.h
      ? {
          left: `${(cropX / dims.w) * 100}%`,
          top: `${(cropY / dims.h) * 100}%`,
          width: `${(cropWidth / dims.w) * 100}%`,
          height: `${(cropHeight / dims.h) * 100}%`,
        }
      : {};

  return (
    <div className="app">
      <header>
        <h1>🖼️ Image Studio</h1>
        <p>Upload an image, then resize, crop, rotate, filter or watermark it.</p>
      </header>

      {error && (
        <div className="error" onClick={() => setError("")}>
          ⚠️ {error} <span>(click to dismiss)</span>
        </div>
      )}

      {!current ? (
        <div
          className={`dropzone ${dragOver ? "over" : ""}`}
          onClick={() => fileInput.current.click()}
          onDragOver={(e) => {
            e.preventDefault();
            setDragOver(true);
          }}
          onDragLeave={() => setDragOver(false)}
          onDrop={(e) => {
            e.preventDefault();
            setDragOver(false);
            handleFile(e.dataTransfer.files[0]);
          }}
        >
          <div className="big">{busy ? "Uploading…" : "📤 Click or drag an image here"}</div>
          <small>PNG, JPG, GIF · up to 10 MB</small>
        </div>
      ) : (
        <div className="workspace">
          <section className="preview">
            <div className={`preview-images ${compare ? "comparing" : ""}`}>
              {compare && (
                <div className="comparison-panel" key="before">
                  <div className="canvas">
                    <img src={imageUrl(history[0].id)} alt={`Original: ${history[0].filename}`} />
                  </div>
                  <div className="comparison-caption">Before</div>
                </div>
              )}
              <div className="comparison-panel" key="after">
                <div className="canvas">
                  <div
                    className="image-frame"
                    onPointerDown={compare ? undefined : startCropSelection}
                    onPointerMove={compare ? undefined : moveCropSelection}
                    onPointerUp={finishCropSelection}
                    onPointerCancel={finishCropSelection}
                  >
                    <img
                      ref={imageRef}
                      key={current.id}
                      src={imageUrl(current.id)}
                      alt={current.filename}
                      onLoad={onImgLoad}
                      draggable="false"
                    />
                    {!compare && dims.w > 0 && (
                      <div className="crop-selection" style={cropSelectionStyle} aria-hidden="true" />
                    )}
                  </div>
                  {busy && <div className="overlay">Processing…</div>}
                </div>
                {compare && <div className="comparison-caption">After</div>}
              </div>
            </div>
            <div className="meta">
              <strong>{current.filename}</strong>
              <span>
                {dims.w}×{dims.h}px · {fmtSize(current.size)} · id #{current.id}
              </span>
            </div>
            <div className="row">
              <button
                disabled={busy || history.length < 2}
                onClick={() => {
                  setHistory((h) => h.slice(0, -1));
                  setCompare(false);
                }}
              >
                ↩ Undo
              </button>
              <button disabled={busy} onClick={() => run(() => downloadImage(current.id, current.filename))}>
                ⬇ Download
              </button>
              <button
                disabled={busy || history.length < 2}
                onClick={() => setCompare((value) => !value)}
              >
                {compare ? "Hide comparison" : "⇄ Compare"}
              </button>
              <button disabled={busy} onClick={() => fileInput.current.click()}>
                📤 New image
              </button>
              <button
                disabled={busy}
                className="ghost"
                onClick={() => {
                  setHistory([history[0]]);
                  setCompare(false);
                }}
              >
                Reset to original
              </button>
            </div>
          </section>

          <aside className="tools">
            <div className="card">
              <h3>Resize</h3>
              <div className="fields">
                <label>W<input type="number" min="1" value={resize.width} onChange={resizeInput("width")} /></label>
                <label>H<input type="number" min="1" value={resize.height} onChange={resizeInput("height")} /></label>
              </div>
              <label className="check-label">
                <input
                  type="checkbox"
                  checked={resizeLocked}
                  onChange={(e) => setResizeLocked(e.target.checked)}
                />
                Lock aspect ratio
              </label>
              <button disabled={busy} onClick={() => apply("resize", resize)}>Apply resize</button>
            </div>

            <div className="card">
              <h3>Crop</h3>
              <p className="hint">Drag on the image to select the crop area.</p>
              <div className="fields four">
                <label>X<input type="number" min="0" value={crop.x} onChange={num(setCrop, "x")} /></label>
                <label>Y<input type="number" min="0" value={crop.y} onChange={num(setCrop, "y")} /></label>
                <label>W<input type="number" min="1" value={crop.width} onChange={num(setCrop, "width")} /></label>
                <label>H<input type="number" min="1" value={crop.height} onChange={num(setCrop, "height")} /></label>
              </div>
              <button disabled={busy} onClick={() => apply("crop", crop)}>Apply crop</button>
            </div>

            <div className="card">
              <h3>Rotate</h3>
              <div className="row">
                <button disabled={busy} onClick={() => apply("rotate", { angle: 90 })}>⟳ 90°</button>
                <button disabled={busy} onClick={() => apply("rotate", { angle: 180 })}>180°</button>
                <button disabled={busy} onClick={() => apply("rotate", { angle: 270 })}>⟲ 90°</button>
              </div>
            </div>

            <div className="card">
              <h3>Filters</h3>
              <div className="row">
                <button disabled={busy} onClick={() => apply("grayscale")}>Grayscale</button>
                <button disabled={busy} onClick={() => apply("sepia")}>Sepia</button>
              </div>
            </div>

            <div className="card">
              <h3>Watermark</h3>
              <input type="text" value={text} onChange={(e) => setText(e.target.value)} placeholder="Watermark text" />
              <button disabled={busy || !text.trim()} onClick={() => apply("watermark", { text })}>
                Add watermark
              </button>
            </div>
          </aside>

          {history.length > 1 && (
            <section className="history">
              <h3>Edit history</h3>
              <div className="thumbs">
                {history.map((h, i) => (
                  <button
                    key={h.id}
                    className={`thumb ${i === history.length - 1 ? "active" : ""}`}
                    onClick={() => setHistory(history.slice(0, i + 1))}
                    title={h.filename}
                  >
                    <img src={imageUrl(h.id)} alt="" />
                    <span>{i === 0 ? "Original" : `Step ${i}`}</span>
                  </button>
                ))}
              </div>
            </section>
          )}
        </div>
      )}

      <input
        ref={fileInput}
        type="file"
        accept="image/*"
        hidden
        onChange={(e) => {
          handleFile(e.target.files[0]);
          e.target.value = "";
        }}
      />
    </div>
  );
}
