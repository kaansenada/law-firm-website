interface LoadFailureProps {
  message: string;
  onRetry: () => void;
}

export default function LoadFailure({ message, onRetry }: LoadFailureProps) {
  return (
    <>
      <p className="status status--error" role="alert">
        {message}
      </p>
      <button type="button" className="button" onClick={onRetry}>
        Tekrar dene
      </button>
    </>
  );
}
