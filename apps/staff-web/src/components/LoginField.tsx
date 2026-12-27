import type { RefObject } from 'react';

interface LoginFieldProps {
  label: string;
  name: string;
  autoComplete: 'username' | 'current-password';
  value: string;
  onChange: (value: string) => void;
  type?: 'text' | 'password';
  ref?: RefObject<HTMLInputElement | null>;
}

export default function LoginField({ label, name, onChange, type = 'text', ...input }: LoginFieldProps) {
  return (
    <div className="form__field">
      <label className="form__label" htmlFor={name}>
        {label}
      </label>
      <input
        {...input}
        id={name}
        name={name}
        type={type}
        className="form__input"
        required
        autoCapitalize="none"
        spellCheck={false}
        onChange={(event) => onChange(event.target.value)}
      />
    </div>
  );
}
