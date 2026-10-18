import { statusLabel } from '../format.js';

/** Coloured pill for requisition, approval and purchase order statuses (colours are in index.css). */
export default function StatusBadge({ status }) {
  return <span className={`badge badge-${status}`}>{statusLabel(status)}</span>;
}
