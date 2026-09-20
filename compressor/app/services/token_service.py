import tiktoken

# cl100k_base is the encoding used by GPT-3.5/GPT-4 and is a
# reasonable general-purpose approximation for token counting.
_encoding = tiktoken.get_encoding("cl100k_base")


def count_tokens(text: str) -> int:
    return len(_encoding.encode(text))