export function Planned({ title, detail }: { title: string; detail: string }) {
  return (
    <section className="planned">
      <div className="page-header"><h1 className="page-title">{title}</h1></div>
      <div className="card">
        <h2>Planned</h2>
        <p>{detail}</p>
        <p>This page is only visible in development builds until it works.</p>
      </div>
    </section>
  );
}
