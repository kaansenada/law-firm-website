import { Link } from 'react-router';

export default function MessagePage() {
  return (
    <>
      <p>Mesaj sayfası henüz hazır değil.</p>
      <p>
        <Link to="/" className="more-link">
          ‹ Mesaj listesi
        </Link>
      </p>
    </>
  );
}
