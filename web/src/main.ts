function createUI() {
  const container = document.createElement('div');
  container.style.fontFamily = 'Arial, sans-serif'; container.style.padding = '12px';
  const title = document.createElement('h2'); title.innerText = 'Edge Detection Viewer (Web)'; container.appendChild(title);
  const img = document.createElement('img'); img.id = 'frame'; img.width = 640; img.alt = 'processed frame'; container.appendChild(img);
  const info = document.createElement('div'); info.id = 'info'; info.style.marginTop = '8px'; container.appendChild(info);
  document.body.appendChild(container);
  const sampleBase64 = 'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR4nGNgYAAAAAMAASsJTYQAAAAASUVORK5CYII=';
  (document.getElementById('frame') as HTMLImageElement).src = 'data:image/png;base64,' + sampleBase64;
  info.innerText = 'FPS: -- | Resolution: 1x1 (sample)';
}
window.addEventListener('load', createUI);
