export default function AlertBanner({ variant = 'info', message }) {
  if (!message) {
    return null;
  }
  return (
    <div role="alert" className={`lf-alert lf-alert-${variant}`}>
      {message}
    </div>
  );
}
