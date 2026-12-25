export default function Header({ apiBase }) {
  return (
    <header className="topbar">
      <div className="brand">🍅 Tomato Live</div>
      <a href={`${apiBase}/docs`} target="_blank" rel="noreferrer">
        OpenAPI Docs →
      </a>
    </header>
  );
}
