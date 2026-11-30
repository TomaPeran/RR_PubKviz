/** Polje forme s oznakom, porukom o grešci i opcionalnim gumbom (npr. prikaži lozinku). */
export default function Field({ name, label, error, hint, toggle, ...inputProps }) {
  return (
    <div className="field">
      <label className="field__label" htmlFor={name}>
        {label}
      </label>
      <div className={`field__control${toggle ? ' field__control--toggle' : ''}`}>
        <input
          id={name}
          name={name}
          aria-invalid={!!error}
          aria-describedby={error ? `${name}-error` : undefined}
          {...inputProps}
        />
        {toggle}
      </div>
      {error ? (
        <span className="field__error" id={`${name}-error`}>
          {error}
        </span>
      ) : (
        hint && <span className="field__hint">{hint}</span>
      )}
    </div>
  )
}
