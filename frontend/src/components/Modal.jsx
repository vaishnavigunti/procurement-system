/** A centred pop-up window. Clicking the dark area closes it. */
export default function Modal({ title, onClose, wide = false, children }) {
  return (
    <div className="overlay" onClick={onClose}>
      <div className={`dialog${wide ? ' dialog-wide' : ''}`} onClick={(e) => e.stopPropagation()}>
        <h3>{title}</h3>
        {children}
      </div>
    </div>
  );
}
