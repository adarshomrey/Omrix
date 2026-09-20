import re


def compress_prompt(text: str) -> str:
    """
    Simple regex-based compression:
    - Removes multi-line comments (/* ... */)
    - Removes single-line comments (// ... and # ...)
    - Removes blank/empty lines
    - Strips trailing whitespace
    """
    # Remove multi-line comments
    text = re.sub(r'/\*.*?\*/', '', text, flags=re.DOTALL)

    # Remove single-line comments (// style and # style)
    text = re.sub(r'//.*', '', text)
    text = re.sub(r'#.*', '', text)

    # Strip trailing whitespace per line, drop empty lines
    lines = [line.rstrip() for line in text.split('\n')]
    lines = [line for line in lines if line.strip() != '']

    return '\n'.join(lines)