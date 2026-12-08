export const money = (value) =>
  Number(value ?? 0).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });

export const dateTime = (iso) => (iso ? new Date(iso).toLocaleString() : '');

export const statusLabel = (status) => (status ?? '').replaceAll('_', ' ');
