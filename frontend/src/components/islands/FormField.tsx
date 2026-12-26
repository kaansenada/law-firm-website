import type { InputHTMLAttributes, ReactNode } from 'react';

interface FieldErrorTextProps {
  id: string;
  message: string | undefined;
}

export function FieldErrorText({ id, message }: FieldErrorTextProps) {
  if (!message) return null;
  return (
    <p id={id} className="form__error">
      {message}
    </p>
  );
}

type NativeProps = Pick<
  InputHTMLAttributes<HTMLInputElement>,
  'autoComplete' | 'inputMode' | 'maxLength' | 'required'
>;

interface FormFieldProps extends NativeProps {
  id: string;
  name: string;
  label: ReactNode;
  value: string;
  error: string | undefined;
  onValueChange: (value: string) => void;
  hint?: string;
  type?: 'text' | 'email' | 'tel';
  textareaRows?: number;
}

export default function FormField({
  id,
  label,
  error,
  onValueChange,
  hint,
  type = 'text',
  textareaRows,
  ...native
}: FormFieldProps) {
  const errorId = `${id}-error`;
  const hintId = `${id}-hint`;
  const describedBy = [hint && hintId, error && errorId].filter(Boolean).join(' ');

  const control = {
    ...native,
    id,
    className: 'form__input',
    'aria-required': native.required,
    'aria-invalid': error ? true : undefined,
    'aria-describedby': describedBy || undefined,
  };

  return (
    <div className="form__field">
      <label className="form__label" htmlFor={id}>
        {label}
      </label>
      {hint && (
        <p id={hintId} className="form__guidance">
          {hint}
        </p>
      )}
      {textareaRows ? (
        <textarea {...control} rows={textareaRows} onChange={(event) => onValueChange(event.target.value)} />
      ) : (
        <input {...control} type={type} onChange={(event) => onValueChange(event.target.value)} />
      )}
      <FieldErrorText id={errorId} message={error} />
    </div>
  );
}
